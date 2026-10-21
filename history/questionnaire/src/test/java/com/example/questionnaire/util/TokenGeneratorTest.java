package com.example.questionnaire.util;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Utility to generate JWT tokens for JMeter testing.
 * Reads CSV files from src/main/resources/static and outputs token CSVs to jmeter/ folder.
 */
public class TokenGeneratorTest {

    // Secret from application.yml
    private String secret = "357638792F423F4528482B4D6251655468576D5A7134743777217A25432A462D";
    private Long expiration = 259200000L; // 3 days

    @Test
    public void generateTokensForJMeter() throws IOException {
        // Locate project root
        File currentDir = new File(System.getProperty("user.dir"));
        File projectRoot = currentDir;
        if (new File(currentDir, "questionnaire").exists()) {
            projectRoot = new File(currentDir, "questionnaire");
        } else if (currentDir.getName().equals("questionnaire") && new File(currentDir.getParentFile(), "questionnaire").exists()) {
            // Already in module, maybe?
            // If user.dir is /.../questionnaire/questionnaire, then we are in module.
        }
        
        // Adjust paths
        File staticDir = new File(projectRoot, "src/main/resources/static");
        if (!staticDir.exists()) {
             // Try assuming we are in root and module is 'questionnaire'
             staticDir = new File(projectRoot, "questionnaire/src/main/resources/static");
             if (!staticDir.exists()) {
                 System.err.println("Could not find static directory.");
                 return;
             }
             // Update projectRoot to be the module root for output convenience
             projectRoot = new File(projectRoot, "questionnaire");
        }

        File jmeterDir = new File(projectRoot.getParentFile(), "jmeter");
        if (!jmeterDir.exists()) {
            jmeterDir.mkdirs();
        }

        System.out.println("Reading from: " + staticDir.getAbsolutePath());
        System.out.println("Writing to: " + jmeterDir.getAbsolutePath());

        // Process files
        generateForFile(new File(staticDir, "primary_student.csv"), new File(jmeterDir, "primary_student_tokens.csv"));
        generateForFile(new File(staticDir, "primary_student_sp.csv"), new File(jmeterDir, "primary_student_sp_tokens.csv"));
        generateForFile(new File(staticDir, "junior_student.csv"), new File(jmeterDir, "junior_student_tokens.csv"));
        generateForFile(new File(staticDir, "junior_student_sp.csv"), new File(jmeterDir, "junior_student_sp_tokens.csv"));
        generateForFile(new File(staticDir, "school_number.csv"), new File(jmeterDir, "school_number_tokens.csv"));
    }

    private void generateForFile(File inputFile, File outputFile) throws IOException {
        if (!inputFile.exists()) {
            System.out.println("Skipping " + inputFile.getName() + " (not found)");
            return;
        }

        List<String> lines = Files.readAllLines(inputFile.toPath(), StandardCharsets.UTF_8);
        List<String> outputLines = new ArrayList<>();
        outputLines.add("username,token");

        for (String line : lines) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            
            // Skip header if present
            if (s.toLowerCase().contains("username") || s.contains("账号")) continue;

            String username = s;
            if (s.contains(",")) {
                username = s.split(",")[0].trim();
            }
            
            if (!username.isEmpty()) {
                String token = generateToken(username);
                outputLines.add(username + "," + token);
            }
        }

        Files.write(outputFile.toPath(), outputLines, StandardCharsets.UTF_8);
        System.out.println("Generated tokens for " + inputFile.getName() + " -> " + outputFile.getName());
    }

    private String generateToken(String username) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(username)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
