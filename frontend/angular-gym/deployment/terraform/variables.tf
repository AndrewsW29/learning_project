variable "cluster_name" {
  type    = string
  default = "bank"
}
variable "environment" {
  type        = string
  description = "dev (the only environment); part of resource names and the state key"
  validation {
    condition     = contains(["dev"], var.environment)
    error_message = "environment must be dev."
  }
}
variable "service_name" {
  type    = string
  default = "angular-bank"
}
variable "service_port" {
  type    = number
  default = 80
}
variable "image_name" {
  type        = string
  description = "Glance image (Ubuntu or Debian cloud image) for the VM"
}
variable "flavor" {
  type        = string
  description = "Nova flavor"
}
variable "network_name" {
  type        = string
  description = "Platform network (output of deployment/platform)"
}
variable "subnet_name" {
  type        = string
  description = "Platform subnet (output of deployment/platform)"
}
variable "keypair_name" {
  type        = string
  description = "Platform keypair (output of deployment/platform)"
}
variable "external_network" {
  type        = string
  description = "External network that provides floating IPs"
}
variable "allowed_cidr" {
  type        = string
  description = "Source range for SSH, Kubernetes API and the service port"
}
variable "floating_cidr" {
  type        = string
  description = "Floating IP range the runner's traffic arrives from (lab host NAT); allowed for SSH and the Kubernetes API"
  default     = "172.24.4.0/24"
}
variable "k3s_version" {
  type    = string
  default = "v1.30.5+k3s1"
}
variable "data_volume_size_gb" {
  type        = number
  description = "Cinder volume for PostgreSQL data; 0 for stateless services"
  default     = 0
}
variable "k3s_token" {
  type        = string
  sensitive   = true
  description = "Shared secret for the k3s server"
}
variable "registry_endpoint" {
  type        = string
  description = "Private registry host:port (output registry_endpoint of deployment/platform)"
}
variable "registry_ca_pem" {
  type        = string
  description = "Public CA certificate (PEM) that signed the registry certificate"
}
variable "private_ip" {
  type        = string
  description = "Fixed address of the frontend on the platform subnet, form 192.168.0.NN (FR-022)"
  validation {
    condition     = can(regex("^192\\.168\\.0\\.[0-9]{1,3}$", var.private_ip))
    error_message = "private_ip must have the form 192.168.0.NN."
  }
}
variable "web_cidr" {
  type        = string
  default     = "0.0.0.0/0"
  description = "Source range for the frontend web port (entry point)"
}
