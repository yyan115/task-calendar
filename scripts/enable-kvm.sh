#!/usr/bin/env bash
# Gives the CI user access to hardware acceleration for the emulator.
set -euo pipefail
# A command that fails inside $( ) ends the script too.
shopt -s inherit_errexit
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
