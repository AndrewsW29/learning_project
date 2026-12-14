output "floating_ip" {
  value = openstack_networking_floatingip_v2.this.address
}
output "private_ip" {
  value = openstack_networking_port_v2.this.all_fixed_ips[0]
}
output "kubeconfig_command" {
  value = "ssh ubuntu@${openstack_networking_floatingip_v2.this.address} 'sudo cat /etc/rancher/k3s/k3s.yaml' | sed 's#127.0.0.1#${openstack_networking_floatingip_v2.this.address}#' > kubeconfig-angular-bank.yaml"
}
