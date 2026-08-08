############################################
# Minimal AWS-oriented skeleton
# Fill subnet/VPC IDs and images per environment before apply.
############################################

# --- Networking (existing VPC or module stub) ---

data "aws_vpc" "selected" {
  count = var.vpc_id != "" ? 1 : 0
  id    = var.vpc_id
}

# Optional module stub — replace with a real VPC module when provisioning greenfield.
# module "vpc" {
#   source  = "terraform-aws-modules/vpc/aws"
#   version = "~> 5.0"
#   name    = "${var.project_name}-${var.environment}"
#   cidr    = "10.0.0.0/16"
#   ...
# }

locals {
  name_prefix = "${var.project_name}-${var.environment}"
  vpc_id      = try(data.aws_vpc.selected[0].id, var.vpc_id)
}

# --- Security groups ---

resource "aws_security_group" "alb" {
  count       = local.vpc_id != "" ? 1 : 0
  name        = "${local.name_prefix}-alb"
  description = "ALB ingress (HTTPS)"
  vpc_id      = local.vpc_id

  ingress {
    description = "HTTPS"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = { Name = "${local.name_prefix}-alb" }
}

resource "aws_security_group" "api" {
  count       = local.vpc_id != "" ? 1 : 0
  name        = "${local.name_prefix}-api"
  description = "API tasks/instances"
  vpc_id      = local.vpc_id

  ingress {
    description     = "From ALB"
    from_port       = 8080
    to_port         = 8080
    protocol        = "tcp"
    security_groups = [aws_security_group.alb[0].id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = { Name = "${local.name_prefix}-api" }
}

resource "aws_security_group" "data" {
  count       = local.vpc_id != "" ? 1 : 0
  name        = "${local.name_prefix}-data"
  description = "RDS Postgres + ElastiCache Redis"
  vpc_id      = local.vpc_id

  ingress {
    description     = "Postgres from API"
    from_port       = 5432
    to_port         = 5432
    protocol        = "tcp"
    security_groups = [aws_security_group.api[0].id]
  }

  ingress {
    description     = "Redis from API"
    from_port       = 6379
    to_port         = 6379
    protocol        = "tcp"
    security_groups = [aws_security_group.api[0].id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = { Name = "${local.name_prefix}-data" }
}

# --- HTTPS ALB listener skeleton ---

resource "aws_lb" "app" {
  count              = local.vpc_id != "" && length(var.public_subnet_ids) > 0 ? 1 : 0
  name               = substr("${local.name_prefix}-alb", 0, 32)
  internal           = false
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb[0].id]
  subnets            = var.public_subnet_ids

  tags = { Name = "${local.name_prefix}-alb" }
}

resource "aws_lb_target_group" "api" {
  count       = local.vpc_id != "" ? 1 : 0
  name        = substr("${local.name_prefix}-api", 0, 32)
  port        = 8080
  protocol    = "HTTP"
  vpc_id      = local.vpc_id
  target_type = "ip"

  health_check {
    path                = "/actuator/health/readiness"
    healthy_threshold   = 2
    unhealthy_threshold = 3
    timeout             = 5
    interval            = 15
    matcher             = "200"
  }
}

resource "aws_lb_listener" "https" {
  count             = length(aws_lb.app) > 0 && var.certificate_arn != "" ? 1 : 0
  load_balancer_arn = aws_lb.app[0].arn
  port              = 443
  protocol          = "HTTPS"
  ssl_policy        = "ELBSecurityPolicy-TLS13-1-2-2021-06"
  certificate_arn   = var.certificate_arn

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.api[0].arn
  }
}

# --- ECS/Fargate placeholder (or swap for EC2 ASG) ---

resource "aws_ecs_cluster" "main" {
  name = "${local.name_prefix}-cluster"

  setting {
    name  = "containerInsights"
    value = "enabled"
  }
}

# Placeholder task/service definitions — wire images, secrets, and networking per env.
# resource "aws_ecs_task_definition" "api" { ... }
# resource "aws_ecs_service" "api" { ... }
#
# EC2 alternative placeholder:
# resource "aws_instance" "api" { ... }
# resource "aws_autoscaling_group" "api" { ... }

# --- ElastiCache Redis (placeholder subnet group; enable when subnets provided) ---

resource "aws_elasticache_subnet_group" "redis" {
  count      = length(var.private_subnet_ids) > 0 ? 1 : 0
  name       = "${local.name_prefix}-redis"
  subnet_ids = var.private_subnet_ids
}

resource "aws_elasticache_cluster" "redis" {
  count                = length(aws_elasticache_subnet_group.redis) > 0 && local.vpc_id != "" ? 1 : 0
  cluster_id           = substr("${local.name_prefix}-redis", 0, 40)
  engine               = "redis"
  node_type            = var.redis_node_type
  num_cache_nodes      = 1
  port                 = 6379
  parameter_group_name = "default.redis7"
  subnet_group_name    = aws_elasticache_subnet_group.redis[0].name
  security_group_ids   = [aws_security_group.data[0].id]
}

# --- RDS Postgres notes / placeholders ---
# Prefer managed RDS (Postgres 16 + pgvector if required via custom parameter group / AMI notes).
# Do NOT put DB passwords in plaintext TF variables without sensitive = true,
# and prefer aws_secretsmanager_secret_version managed outside of git.
#
# resource "aws_db_subnet_group" "postgres" { ... }
# resource "aws_db_instance" "postgres" {
#   engine         = "postgres"
#   engine_version = "16"
#   db_name        = var.db_name
#   ...
#   # password from Secrets Manager — not var.db_password plaintext
# }

# --- Secrets Manager (names only; set values out-of-band) ---

resource "aws_secretsmanager_secret" "database_password" {
  name                    = "${var.secrets_prefix}/${var.environment}/DATABASE_PASSWORD"
  description             = "Postgres password for ${local.name_prefix}"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret" "redis_password" {
  name                    = "${var.secrets_prefix}/${var.environment}/REDIS_PASSWORD"
  description             = "Redis AUTH token for ${local.name_prefix}"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret" "supabase_jwt_secret" {
  name                    = "${var.secrets_prefix}/${var.environment}/SUPABASE_JWT_SECRET"
  description             = "Supabase JWT secret for ${local.name_prefix}"
  recovery_window_in_days = 7
}

resource "aws_secretsmanager_secret" "openai_api_key" {
  name                    = "${var.secrets_prefix}/${var.environment}/OPENAI_API_KEY"
  description             = "OpenAI API key for ${local.name_prefix}"
  recovery_window_in_days = 7
}
