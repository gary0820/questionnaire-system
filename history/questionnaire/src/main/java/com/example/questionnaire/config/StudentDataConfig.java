package com.example.questionnaire.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Configuration
public class StudentDataConfig {

    @Bean("primaryStudentSet")
    public Set<String> primaryStudentSet() {
        return loadCsvSet("static/primary_student.csv");
    }
    @Bean("primaryStudentSPSet")
    public Set<String> primaryStudentSPSet() {
        return loadCsvSet("static/primary_student_sp.csv");
    }
    @Bean("juniorStudentSet")
    public Set<String> juniorStudentSet() {
        return loadCsvSet("static/junior_student.csv");
    }
        @Bean("juniorStudentSPSet")
    public Set<String> juniorStudentSPSet() {
        return loadCsvSet("static/junior_student_sp.csv");
    }
    
    @Bean("schoolNumberSet")
    public Set<String> schoolNumberSet() {
        return loadCsvSet("static/school_number.csv");
    }

    private Set<String> loadCsvSet(String classpathLocation) {
        Set<String> set = new HashSet<>();
        Resource resource = new ClassPathResource(classpathLocation);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = reader.readLine()) != null) {
                String s = line.trim();
                if (s.isEmpty()) {
                    continue;
                }
                if (first) {
                    String l = s.toLowerCase(Locale.ROOT);
                    if (l.contains("username") || l.contains("账号")) {
                        first = false;
                        continue;
                    }
                }
                first = false;
                String username;
                int idx = s.indexOf(',');
                if (idx >= 0) {
                    username = s.substring(0, idx).trim();
                } else {
                    username = s;
                }
                if (!username.isEmpty()) {
                    set.add(username);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + classpathLocation, e);
        }
        return Collections.unmodifiableSet(set);
    }
}

