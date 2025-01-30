package com.example.healthcheckapi.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@Service
@Configuration
public class DBStatusCheck {

    @Autowired
    private final DataSource dataSource;

    public DBStatusCheck(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @PostConstruct
    public void checkDBConnection() {
        try (Connection connection = dataSource.getConnection()){
            if (connection == null) {
                throw new SQLException("Connection Failed");

            }
            System.out.println("Database connection unsuccessful");
        }catch (SQLException e){
            System.err.println("Database connection failed: " + e.getMessage());
            throw new RuntimeException("Database server is offline. Please check the DB server status");
        }

    }
}
