locals {
  name = "${var.cluster_name}-${var.service_name}-${var.environment}"
  tags = ["bank", var.service_name, var.environment]
}

data "openstack_networking_network_v2" "platform" {
  name = var.network_name
}
data "openstack_networking_subnet_v2" "platform" {
  name = var.subnet_name
}
data "openstack_images_image_v2" "vm" {
  name        = var.image_name
  most_recent = true
}

resource "openstack_networking_secgroup_v2" "this" {
  name        = "${local.name}-sg"
  description = "Access to the ${var.service_name} runtime"
}

resource "openstack_networking_secgroup_rule_v2" "ingress" {
  for_each          = toset(["22", "6443"])
  direction         = "ingress"
  ethertype         = "IPv4"
  protocol          = "tcp"
  port_range_min    = tonumber(each.value)
  port_range_max    = tonumber(each.value)
  remote_ip_prefix  = var.allowed_cidr
  security_group_id = openstack_networking_secgroup_v2.this.id
}

# The runner reaches the VM through its floating IP and the lab host's NAT, so the VM sees a source in the floating range
# (not the runner's 192.168.0.x). Without this rule the deploy job cannot reach SSH or the Kubernetes API.
resource "openstack_networking_secgroup_rule_v2" "ingress_floating" {
  for_each          = toset(["22", "6443"])
  direction         = "ingress"
  ethertype         = "IPv4"
  protocol          = "tcp"
  port_range_min    = tonumber(each.value)
  port_range_max    = tonumber(each.value)
  remote_ip_prefix  = var.floating_cidr
  security_group_id = openstack_networking_secgroup_v2.this.id
}

# Entry point: the web port is open to web_cidr, SSH and the Kubernetes API only to allowed_cidr (CI and admin ranges)
resource "openstack_networking_secgroup_rule_v2" "web" {
  direction         = "ingress"
  ethertype         = "IPv4"
  protocol          = "tcp"
  port_range_min    = var.service_port
  port_range_max    = var.service_port
  remote_ip_prefix  = var.web_cidr
  security_group_id = openstack_networking_secgroup_v2.this.id
}

resource "openstack_networking_port_v2" "this" {
  name               = "${local.name}-port"
  network_id         = data.openstack_networking_network_v2.platform.id
  security_group_ids = [openstack_networking_secgroup_v2.this.id]
  fixed_ip {
    subnet_id  = data.openstack_networking_subnet_v2.platform.id
    ip_address = var.private_ip
  }
}

resource "openstack_compute_instance_v2" "this" {
  name        = local.name
  image_id    = data.openstack_images_image_v2.vm.id
  flavor_name = var.flavor
  key_pair    = var.keypair_name
  tags        = local.tags
  user_data = templatefile("${path.module}/cloud-init/k3s-server.yaml.tftpl", {
    k3s_version     = var.k3s_version
    k3s_token       = var.k3s_token
    registry_ca_b64 = base64encode(var.registry_ca_pem)
    ci_rbac_b64     = filebase64("${path.module}/cloud-init/ci-rbac.yaml")
    registries_b64 = base64encode(templatefile("${path.module}/cloud-init/registries.yaml.tftpl", {
      registry_endpoint = var.registry_endpoint
      registry_ca_pem   = var.registry_ca_pem
    }))
    mount_data  = var.data_volume_size_gb > 0
    floating_ip = openstack_networking_floatingip_v2.this.address
  })
  network {
    port = openstack_networking_port_v2.this.id
  }
}

resource "openstack_networking_floatingip_v2" "this" {
  pool = var.external_network
}

resource "openstack_networking_floatingip_associate_v2" "this" {
  floating_ip = openstack_networking_floatingip_v2.this.address
  port_id     = openstack_networking_port_v2.this.id
}

resource "openstack_blockstorage_volume_v3" "data" {
  count = var.data_volume_size_gb > 0 ? 1 : 0
  name  = "${local.name}-data"
  size  = var.data_volume_size_gb
}

resource "openstack_compute_volume_attach_v2" "data" {
  count       = var.data_volume_size_gb > 0 ? 1 : 0
  instance_id = openstack_compute_instance_v2.this.id
  volume_id   = openstack_blockstorage_volume_v3.data[0].id
}
