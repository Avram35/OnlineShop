#!/usr/bin/env bash
# Jednom, na novom Ubuntu 24.04 serveru, iz korena projekta:
#   sudo bash deploy/setup-server.sh
# Instalira Docker, ukljucuje firewall i automatske bezbednosne zakrpe, dodaje swap
# i zabranjuje SSH prijavu lozinkom. Moze da se pokrene ponovo bez stete.
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then
    echo "Pokreni sa sudo: sudo bash deploy/setup-server.sh" >&2
    exit 1
fi
APP_USER="${SUDO_USER:-azureuser}"

echo "== 1/5 zakrpe i automatske bezbednosne zakrpe"
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get -y upgrade
apt-get install -y ca-certificates curl git ufw unattended-upgrades
dpkg-reconfigure -f noninteractive unattended-upgrades

echo "== 2/5 Docker (zvanicni repozitorijum)"
if ! command -v docker >/dev/null 2>&1; then
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc
    echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
        > /etc/apt/sources.list.d/docker.list
    apt-get update
    apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
systemctl enable --now docker
usermod -aG docker "$APP_USER"     # vazi posle ponovne SSH prijave

echo "== 3/5 firewall: samo SSH, 80 i 443"
ufw default deny incoming
ufw default allow outgoing
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable
# Napomena: Docker sam otvara portove kontejnera mimo ufw-a. Zato docker-compose.prod.yml
# napolje objavljuje samo 80 i 443 (Caddy), a pravila u Azure-u (NSG) su druga brava.

echo "== 4/5 swap 2 GB (build Jave i React-a na 4 GB RAM-a)"
if ! grep -q '/swapfile' < <(swapon --show); then
    fallocate -l 2G /swapfile
    chmod 600 /swapfile
    mkswap /swapfile
    swapon /swapfile
    grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo "== 5/5 SSH samo kljucem, bez root prijave"
cat > /etc/ssh/sshd_config.d/99-onlineshop.conf <<'EOF'
PasswordAuthentication no
KbdInteractiveAuthentication no
PermitRootLogin no
EOF
sshd -t
systemctl reload ssh

echo
echo "Gotovo. Odjavi se i prijavi ponovo (exit, pa ssh), da bi '$APP_USER' mogao da koristi docker bez sudo."
