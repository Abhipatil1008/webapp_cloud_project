#!/bin/bash

# Load environment variables from /etc/environment
source /etc/environment

echo "========================"
echo "Updating system packages..."
echo "========================"
sudo apt update && sudo apt upgrade -y
sudo apt update && sudo apt install unzip

echo "========================"
echo "Installing required software (Java, Maven, MySQL)..."
echo "========================"
sudo apt install -y openjdk-17-jdk maven mysql-server unzip

# Verify Java installation
java -version
mvn -version

echo "========================"
echo "Configuring MySQL..."
echo "========================"

# Ensure MySQL is running
sudo systemctl start mysql
sudo systemctl enable mysql

# Create database and user securely using environment variables
sudo mysql -e "CREATE DATABASE IF NOT EXISTS healthcheck_db;"
sudo mysql -e "CREATE USER IF NOT EXISTS '$DB_USER'@'localhost' IDENTIFIED BY '$DB_PASSWORD';"
sudo mysql -e "GRANT ALL PRIVILEGES ON healthcheck_db.* TO '$DB_USER'@'localhost';"
sudo mysql -e "FLUSH PRIVILEGES;"

echo "========================"
echo "MySQL database setup completed!"
echo "========================"

echo "========================"
echo "👤 Creating application user and group..."
echo "========================"
# Create a new group and user
if ! getent group webappgroup > /dev/null; then
    sudo groupadd webappgroup
fi

if ! id -u webappuser > /dev/null 2>&1; then
    sudo useradd -m -g webappgroup webappuser
fi

echo "========================"
echo "Unzipping application..."
echo "========================"
# Ensure /opt/csye6225 exists
sudo mkdir -p /opt/csye6225

# Move and unzip the application (assumes ZIP is already on the server)
sudo unzip /root/Abhishek_Patil_002319098_1.zip -d /opt/csye6225/

# Set permissions
sudo chown -R webappuser:webappgroup /opt/csye6225
sudo chmod -R 755 /opt/csye6225

echo "========================"
echo "Setup completed successfully!"
echo "========================"
