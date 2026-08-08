variable "project_name" {
  description = "Short project identifier used in resource names"
  type        = string
  default     = "auto-job-apply"
}

variable "environment" {
  description = "Deployment environment (dev|staging|prod)"
  type        = string
}

variable "aws_region" {
  description = "AWS region"
  type        = string
  default     = "us-east-1"
}

variable "vpc_id" {
  description = "Existing VPC ID (data source). Leave empty to skip VPC data lookup in skeleton."
  type        = string
  default     = ""
}

variable "public_subnet_ids" {
  description = "Public subnet IDs for ALB"
  type        = list(string)
  default     = []
}

variable "private_subnet_ids" {
  description = "Private subnet IDs for ECS/RDS/ElastiCache"
  type        = list(string)
  default     = []
}

variable "container_image_api" {
  description = "ECR/image URI for the API (placeholder until CD publishes)"
  type        = string
  default     = ""
}

variable "container_image_web" {
  description = "ECR/image URI for the web app (placeholder until CD publishes)"
  type        = string
  default     = ""
}

variable "certificate_arn" {
  description = "ACM certificate ARN for HTTPS ALB listener"
  type        = string
  default     = ""
}

variable "db_name" {
  description = "Postgres database name (RDS placeholder)"
  type        = string
  default     = "auto_job_apply"
}

variable "redis_node_type" {
  description = "ElastiCache node type placeholder"
  type        = string
  default     = "cache.t4g.micro"
}

# Mark secret-related inputs sensitive. Prefer Secrets Manager ARNs / names
# over plaintext passwords in TF variables (and never commit tfvars with secrets).
variable "secrets_prefix" {
  description = "Prefix for aws_secretsmanager_secret names (values set outside Terraform)"
  type        = string
  default     = "auto-job-apply"
}
