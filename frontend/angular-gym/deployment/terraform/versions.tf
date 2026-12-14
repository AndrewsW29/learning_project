terraform {
  required_version = ">= 1.6.0"
  required_providers {
    openstack = {
      source  = "terraform-provider-openstack/openstack"
      version = "~> 3.0"
    }
  }
  # Remote state is mandatory (Constitution VI): PostgreSQL at the IP in TFSTATE_DB_HOST over verify-ca TLS (no DNS in the homelab).
  # conn_str and schema_name are passed at init by ci/run.sh; PGUSER and PGPASSWORD come from secrets.
  backend "pg" {}
}

# Credentials come from OS_* environment variables or clouds.yaml, never from this repository.
provider "openstack" {}
