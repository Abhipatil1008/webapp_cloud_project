packer {
  required_plugins {
    amazon = {
      version = ">= 1.0.0", "< 2.0.0"
      source  = "github.com/hashicorp/amazon"
    }
    googlecompute = {
      version = ">= 1.0.0", "< 2.0.0"
      source  = "github.com/hashicorp/googlecompute"
    }
  }
}

variable "aws_region" {
  default = "us-east-1"
}

variable "profile_name" {
  default = "{{ env `PROFILE_NAME` }}"
}

variable "gcp_project_id" {
  default = "{{ env `GCP_PROJECT_ID` }}"
}

variable "db_user" {
  default = "{{ env `DB_USER` }}"
}

variable "db_password" {
  default = "{{ env `DB_PASSWORD` }}"
}



source "amazon-ebs" "ubuntu" {
  ami_name      = "healthcheckapi-image-{{timestamp}}"
  profile      = var.profile_name  
  provisioner "shell" {
    inline = [
      "echo Profile Name: ${var.profile_name}"
    ]
  }
  region        = var.aws_region
  instance_type = "t2.micro"
  source_ami    = "ami-04b4f1a9cf54c11d0"
  vpc_filter {
    filters = {
      is-default = "true"
    }
  }
  ssh_username  = "ubuntu"
}

source "googlecompute" "ubuntu" {
  project_id      = var.gcp_project_id
  source_image    = "ubuntu-2404-lts"
  machine_type    = "e2-medium"
  zone            = "us-central1-a"
  image_name      = "healthcheckapi-image-{{timestamp}}"
  image_family    = "healthcheckapi-family"
  image_project   = var.gcp_project_id
}

build {
  sources = ["source.amazon-ebs.ubuntu", "source.googlecompute.ubuntu"]

  provisioner "shell" {
    inline = [
      "echo '========================'",
      "echo 'Updating system packages...'",
      "echo '========================'",
      "sudo apt-get update -y && sudo apt-get upgrade -y",
      "sudo apt-get install -y unzip",
      
      "echo '========================'",
      "echo 'Installing required software (Java, Maven, MySQL)...'",
      "echo '========================'",
      "sudo apt-get install -y openjdk-17-jdk maven mysql-server unzip",

      # Verify installations
      "java -version",
      "mvn -version",

      "echo '========================'",
      "echo 'Configuring MySQL...'",
      "echo '========================'",

      # Ensure MySQL is running
      "sudo systemctl start mysql",
      "sudo systemctl enable mysql",

      # Create database and user
      "sudo mysql -e \"CREATE DATABASE IF NOT EXISTS healthcheck_db;\"",
      "sudo mysql -e \"CREATE USER IF NOT EXISTS '${var.db_user}'@'localhost' IDENTIFIED BY '${var.db_password}';\"",
      "sudo mysql -e \"GRANT ALL PRIVILEGES ON healthcheck_db.* TO '${var.db_user}'@'localhost';\"",
      "sudo mysql -e \"FLUSH PRIVILEGES;\"",

      "echo '========================'",
      "echo 'MySQL database setup completed!'",
      "echo '========================'",

      # Create a non-login system user
      "sudo useradd -r -m -s /usr/sbin/nologin csye6225",

      # Create application directory and set permissions
      "sudo mkdir -p /opt/healthcheckapi",
      "sudo chown -R csye6225:csye6225 /opt/healthcheckapi"
    ]
  }

  provisioner "file" {
    source      = "/tmp/healthcheckapi.jar"   # Path where the artifact is stored temporarily
    destination = "/home/csye6225/healthcheckapi.jar"  # Destination in the custom image
  }

  provisioner "file" {
    source      = "healthcheckapi.service"
    destination = "/etc/systemd/system/healthcheckapi.service"
  }

  provisioner "shell" {
    inline = [
      "sudo systemctl daemon-reload",
      "sudo systemctl enable healthcheckapi",
      "sudo systemctl start healthcheckapi"
    ]
  }
}
