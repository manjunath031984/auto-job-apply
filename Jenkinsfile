pipeline {
  agent any

  options {
    timestamps()
    disableConcurrentBuilds()
    timeout(time: 90, unit: 'MINUTES')
  }

  environment {
    JAVA_HOME = tool name: 'JDK21', type: 'jdk'
    PATH = "${JAVA_HOME}/bin:${env.PATH}"
    POSTGRES_PASSWORD = "${env.POSTGRES_PASSWORD ?: 'ci-postgres-password'}"
    SUPABASE_JWT_SECRET = "${env.SUPABASE_JWT_SECRET ?: 'ci-jwt-secret-not-for-prod'}"
    SPRING_PROFILES_ACTIVE = 'prod'
    NEXT_PUBLIC_API_BASE_URL = 'http://localhost:8080/api/v1'
    IMAGE_API = 'aja-api:ci'
    IMAGE_WEB = 'aja-web:ci'
  }

  stages {
    stage('Checkout') {
      steps {
        checkout scm
      }
    }

    stage('Build') {
      steps {
        dir('backend') {
          sh 'mvn -B -q -DskipTests package'
        }
        dir('web') {
          sh 'npm ci'
          sh 'npm run build'
        }
      }
    }

    stage('Unit Tests') {
      steps {
        dir('backend') {
          // Fail pipeline if critical unit tests fail (*IT excluded)
          sh "mvn -B test -Dtest='!*IT' -DfailIfNoTests=false"
        }
      }
    }

    stage('Integration Tests') {
      steps {
        dir('backend') {
          // Fail pipeline if critical integration tests fail
          sh "mvn -B test -Dtest='*IT' -DfailIfNoTests=false"
        }
      }
    }

    stage('Security Scan') {
      steps {
        script {
          def scanned = false
          if (isUnix()) {
            def trivy = sh(script: 'command -v trivy || true', returnStdout: true).trim()
            if (trivy) {
              sh 'trivy fs --severity CRITICAL,HIGH --exit-code 1 --no-progress backend/'
              scanned = true
            }
          }
          if (!scanned) {
            echo 'trivy not installed — falling back to dependency:tree + secret pattern grep'
            dir('backend') {
              sh '''
                set -e
                mvn -q dependency:tree -DoutputFile=target/dependency-tree.txt
                # Soft secret-pattern scan on sources (exclude tests of fixtures if needed)
                if grep -RInE '(api[_-]?key|secret|password|token)\\s*[=:]\\s*[\'\\"][^\'\\"]{8,}' \
                    src/main --include='*.java' --include='*.yml' --include='*.properties' \
                    | grep -viE '(example|placeholder|change-me|\\$\\{|getenv|System\\.getenv)' ; then
                  echo 'Potential hardcoded secrets found' >&2
                  exit 1
                fi
                echo 'Security scan (fallback) completed'
              '''
            }
          }
        }
      }
    }

    stage('Web Tests') {
      steps {
        dir('web') {
          sh 'npm run lint'
          sh 'npm test'
        }
      }
    }

    stage('Android Tests') {
      steps {
        dir('mobile') {
          sh 'npm ci'
          sh 'npm test -- --ci --passWithNoTests'
        }
      }
    }

    stage('Docker Build') {
      steps {
        sh '''
          docker build -t "${IMAGE_API}" --build-arg SKIP_TESTS=true ./backend
          docker build -t "${IMAGE_WEB}" \
            --build-arg NEXT_PUBLIC_API_BASE_URL="${NEXT_PUBLIC_API_BASE_URL}" \
            ./web
        '''
      }
    }

    stage('Container Scan') {
      steps {
        script {
          def trivy = isUnix() ? sh(script: 'command -v trivy || true', returnStdout: true).trim() : ''
          if (trivy) {
            sh """
              trivy image --severity CRITICAL,HIGH --exit-code 1 --no-progress ${IMAGE_API}
              trivy image --severity CRITICAL,HIGH --exit-code 1 --no-progress ${IMAGE_WEB}
            """
          } else {
            echo 'trivy not installed — skipping container image scan (install trivy for CI hardening)'
          }
        }
      }
    }

    stage('Smoke Tests') {
      steps {
        sh '''
          set +e
          export POSTGRES_PASSWORD="${POSTGRES_PASSWORD}"
          export SUPABASE_JWT_SECRET="${SUPABASE_JWT_SECRET}"
          export SPRING_PROFILES_ACTIVE=prod
          docker compose up -d --build postgres redis api
          # Best-effort wait + health checks
          if [ -x ./scripts/smoke-test.sh ]; then
            BASE_URL=http://localhost:8080 TIMEOUT_SECONDS=120 ./scripts/smoke-test.sh
            STATUS=$?
          else
            STATUS=1
          fi
          docker compose logs --no-color api | tail -n 80 || true
          docker compose stop api || true
          exit $STATUS
        '''
      }
    }

    stage('Deployment') {
      // Runs only when prior stages succeeded (default). Deploy when DEPLOY=true; otherwise echo skip.
      steps {
        script {
          if (env.DEPLOY == 'true') {
            echo 'DEPLOY=true — run environment-specific deployment (Terraform / ECS / compose) here'
            sh 'echo "Deployment stage reached; configure target env separately."'
          } else {
            echo 'Skipping deployment (set DEPLOY=true to enable)'
          }
        }
      }
    }
  }

  post {
    always {
      sh 'docker compose down -v --remove-orphans || true'
    }
    failure {
      echo 'Pipeline failed — critical stage(s) did not succeed; deployment will not run.'
    }
    success {
      script {
        if (env.DEPLOY != 'true') {
          echo 'All stages succeeded. Deployment skipped (DEPLOY!=true).'
        }
      }
    }
  }
}
