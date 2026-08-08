output "ecs_cluster_name" {
  description = "ECS cluster name (Fargate/EC2 tasks attach here)"
  value       = aws_ecs_cluster.main.name
}

output "alb_dns_name" {
  description = "Application Load Balancer DNS name (if created)"
  value       = try(aws_lb.app[0].dns_name, null)
}

output "alb_https_listener_arn" {
  description = "HTTPS listener ARN (if certificate provided)"
  value       = try(aws_lb_listener.https[0].arn, null)
}

output "redis_endpoint" {
  description = "ElastiCache Redis primary endpoint (if created)"
  value       = try(aws_elasticache_cluster.redis[0].cache_nodes[0].address, null)
  sensitive   = true
}

output "security_group_api_id" {
  description = "API security group ID"
  value       = try(aws_security_group.api[0].id, null)
}

output "security_group_data_id" {
  description = "Data-tier security group ID"
  value       = try(aws_security_group.data[0].id, null)
}

output "secret_names" {
  description = "Secrets Manager secret names (values set outside Terraform)"
  value = {
    database_password   = aws_secretsmanager_secret.database_password.name
    redis_password      = aws_secretsmanager_secret.redis_password.name
    supabase_jwt_secret = aws_secretsmanager_secret.supabase_jwt_secret.name
    openai_api_key      = aws_secretsmanager_secret.openai_api_key.name
  }
  sensitive = true
}
