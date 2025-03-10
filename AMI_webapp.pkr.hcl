packer {
  required_plugins {
    amazon = {
      version = ">= 1.0.0, < 2.0.0"
      source  = "github.com/hashicorp/amazon"
    }
    googlecompute = {
      version = ">= 1.0.0, < 2.0.0"
      source  = "github.com/hashicorp/googlecompute"
    }
  }
}

variable "aws_region" {
  default = "us-east-1"
}

variable "profile_name" {
  default = "dev"
}

variable "gcp_project_id" {
  default = "dev-project-451905"
}

variable "db_user" {
  default = "appuser"
}

variable "db_password" {
  default = "mysql@aws"
}

variable "aws_demo_account_id" {
  default = "515966494872" # Replace with the actual AWS demo account ID
}

variable "gcp_demo_project_number" {
  default = "488704979361" # Replace with your actual demo project number
}

source "amazon-ebs" "ubuntu" {
  ami_name      = "healthcheckapi-image-{{timestamp}}"
  profile       = var.profile_name
  region        = var.aws_region
  instance_type = "t2.micro"
  source_ami    = "ami-04b4f1a9cf54c11d0"
  vpc_filter {
    filters = {
      is-default = "true"
    }
  }
  ssh_username = "ubuntu"
  ssh_timeout  = "10m"
  tags = {
    Name = "HealthCheckAPI-Instance"
  }
}

source "googlecompute" "ubuntu" {
  project_id          = var.gcp_project_id
  source_image_family = "ubuntu-2404-lts-amd64"
  machine_type        = "e2-medium"
  zone                = "us-central1-a"
  image_name          = "healthcheckapi-image-{{timestamp}}"
  image_family        = "healthcheckapi-family"
  ssh_username        = "ubuntu"
  ssh_timeout         = "10m"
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
    source      = "/tmp/healthcheckapi.jar" # "/tmp/healthcheckapi.jar" path where the artifact is stored temporarily. When running locally use: "C:\\tmp\\healthcheckapi.jar"
    destination = "/tmp/healthcheckapi.jar"
  }

  provisioner "shell" {
    inline = [
      "sudo mv /tmp/healthcheckapi.jar /home/csye6225/healthcheckapi.jar",
      "sudo chown csye6225:csye6225 /home/csye6225/healthcheckapi.jar"
    ]
  }

  provisioner "file" {
    source      = "/tmp/application.properties" # /tmp/application.properties Path where the artifact is stored temporarily. Moving .properties file for the application to run properly. When running locally use- C:\\Users\\Microsoft\\Desktop\\CSYEGithub\\WorkHereOnAssignments\\webapp_remote\\HealthCheckAPI\\src\\main\\resources\\application.properties
    destination = "/tmp/application.properties"
  }

  provisioner "shell" {
    inline = [
      "sudo mv /tmp/application.properties /home/csye6225/application.properties",
      "sudo chown csye6225:csye6225 /home/csye6225/application.properties"
    ]
  }

  provisioner "shell" {
    inline = [
      "echo 'DB_USER=${var.db_user}' | sudo tee -a /etc/environment", # setting environment variables DB_USER and DB_PASSWORD, since they are present in the .properties
      "echo 'DB_PASSWORD=${var.db_password}' | sudo tee -a /etc/environment"
    ]
  }

  provisioner "file" {
    source      = "healthcheckapi.service"
    destination = "/tmp/healthcheckapi.service"
  }

  provisioner "shell" {
    inline = [
      "sudo mv /tmp/healthcheckapi.service /etc/systemd/system/healthcheckapi.service",
      "sudo systemctl daemon-reload",
      "sudo systemctl enable healthcheckapi",
      "sudo systemctl start healthcheckapi"
    ]
  }

  provisioner "shell" {
    inline = [
      "echo '========================'",
      "echo 'Sharing AWS AMI with Demo Account...'",
      "echo '========================'",

      # Retrieve the latest AWS AMI ID
      "AMI_ID=$(aws ec2 describe-images --owners self --filters Name=name,Values=healthcheckapi-image-* --query 'Images | sort_by(@, &CreationDate) | [-1].ImageId' --output text --region ${var.aws_region} --profile ${var.profile_name})",

      "echo 'AMI ID Retrieved: $AMI_ID'",

      # Share the AMI with the AWS demo account
      "aws ec2 modify-image-attribute --image-id $AMI_ID --launch-permission 'Add=[{\"UserId\":\"${var.aws_demo_account_id}\"}]' --region ${var.aws_region} --profile ${var.profile_name}",

      "echo '========================'",
      "echo 'Sharing GCP Image to Demo Project...'",
      "echo '========================'",

      # Retrieve the latest GCP image name
      "IMAGE_NAME=$(gcloud compute images list --project=${var.gcp_project_id} --filter='name:healthcheckapi-image-*' --sort-by=~creationTimestamp --limit=1 --format='value(name)')",

      "echo 'GCP Image Name Retrieved: $IMAGE_NAME'",

      # Share the GCP image with the demo project
      "gcloud compute images add-iam-policy-binding $IMAGE_NAME --project=${var.gcp_project_id} --member='project:${var.gcp_demo_project_number}' --role='roles/compute.imageUser'"
    ]
  }
}
