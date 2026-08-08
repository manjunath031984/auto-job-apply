# Terraform (AWS skeleton)

Minimal AWS infrastructure skeleton for Auto Job Apply: VPC data/module stub, ECS/Fargate (or EC2) placeholders, ElastiCache Redis, RDS Postgres notes, Secrets Manager secret **names**, security groups, and an HTTPS ALB listener skeleton.

## Important

- **Apply is environment-specific.** Copy an example `*.tfvars` per env (`dev`, `staging`, `prod`), set `vpc_id`, subnet IDs, ACM `certificate_arn`, and image URIs before `terraform apply`.
- **Never put secret values in plaintext Terraform variables** (or commit them in `.tfvars` / state-friendly files) without marking those variables `sensitive = true`. Prefer creating `aws_secretsmanager_secret` resources (names only) and setting secret **versions** out-of-band (`aws secretsmanager put-secret-value`, CI OIDC, or a secrets pipeline).
- Secrets Manager secret *names* are safe to manage in Terraform; secret *payloads* should not be stored as non-sensitive TF inputs. State may still contain sensitive attributes — use a remote backend with encryption and restrict IAM access to state.
- This skeleton intentionally leaves RDS instance and ECS task/service resources commented until networking and images are supplied.

## Usage

```bash
cd infra/terraform
terraform init
terraform plan  -var="environment=dev" -var="vpc_id=vpc-xxx" ...
terraform apply -var="environment=dev" ...
```

Wire CI/CD (`DEPLOY=true`) to run plan/apply against the target workspace/backend after image publish.
