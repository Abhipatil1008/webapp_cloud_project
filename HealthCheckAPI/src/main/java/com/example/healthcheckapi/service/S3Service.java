package com.example.healthcheckapi.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.amazonaws.auth.DefaultAWSCredentialsProviderChain;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.model.DeleteObjectRequest;
import com.amazonaws.services.s3.model.PutObjectRequest;
import com.amazonaws.services.s3.model.ObjectMetadata;

import java.io.IOException;
import java.util.UUID;

@Service
public class S3Service {
    private final String bucketName;
    private final AmazonS3 s3Client;
    private final String region;
    public S3Service(@Value("${AWS_REGION}") String region,
                     @Value("${S3_BUCKET}") String bucketName) {
        this.bucketName = bucketName;
        this.region = region;
        this.s3Client = AmazonS3ClientBuilder.standard()
                .withCredentials(new DefaultAWSCredentialsProviderChain())
                .withRegion(region)
                .build();
    }

    public String uploadFileToS3(MultipartFile file, String s3Key) throws IOException {
        String uniqueFileName = UUID.randomUUID().toString() + "_" + file.getOriginalFilename();

        // Set metadata
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(file.getSize());
        metadata.setContentType(file.getContentType());

        // Upload file to S3
        s3Client.putObject(new PutObjectRequest(bucketName, s3Key, file.getInputStream(), metadata));

        return generateS3FileUrl(s3Key); //   // Generate the S3 URL

    }

    /**
     * Method to delete a file from S3
     */
    public void deleteFileFromS3(String s3Key) {
        s3Client.deleteObject(new DeleteObjectRequest(bucketName, s3Key));
    }
    private String generateS3FileUrl(String s3Key) {
        return "https://" + bucketName + ".s3." + region + ".amazonaws.com/" + s3Key;
    }
}
