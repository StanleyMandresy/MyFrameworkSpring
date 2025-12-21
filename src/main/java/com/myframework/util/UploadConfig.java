package com.myframework.util;

import java.io.InputStream;
import java.util.Properties;



public class UploadConfig {
    
    private static Properties properties = new Properties();
    private static boolean loaded = false;
    
    static {
        loadConfig();
    }
    
    private static void loadConfig() {
        try (InputStream input = UploadConfig.class.getClassLoader()
                .getResourceAsStream("upload.properties")) {
            
            if (input != null) {
                properties.load(input);
                loaded = true;
                System.out.println("Configuration upload chargée");
            } else {
                System.err.println("Fichier upload.properties non trouvé");
                setDefaultValues();
            }
        } catch (Exception e) {
            System.err.println("Erreur chargement configuration: " + e.getMessage());
            setDefaultValues();
        }
    }
    
    private static void setDefaultValues() {
        properties.setProperty("upload.max.file.size", "10485760");      // 10MB
        properties.setProperty("upload.max.request.size", "20971520");   // 20MB
        properties.setProperty("upload.file.size.threshold", "1048576"); // 1MB
        properties.setProperty("upload.directory", "uploads");
        properties.setProperty("upload.allowed.extensions", "*");
        properties.setProperty("upload.allow.multiple", "true");
        properties.setProperty("upload.auto.save", "true");
        loaded = true;
    }
    
    public static long getMaxFileSize() {
        return Long.parseLong(properties.getProperty("upload.max.file.size"));
    }
    
    public static long getMaxRequestSize() {
        return Long.parseLong(properties.getProperty("upload.max.request.size"));
    }
    
    public static int getFileSizeThreshold() {
        return Integer.parseInt(properties.getProperty("upload.file.size.threshold"));
    }
    
    public static String getUploadDirectory() {
        return properties.getProperty("upload.directory");
    }
    
    public static String[] getAllowedExtensions() {
        String extensions = properties.getProperty("upload.allowed.extensions");
        if ("*".equals(extensions) || extensions == null || extensions.isEmpty()) {
            return new String[0]; // Tous autorisés
        }
        return extensions.split(",");
    }
    
    public static boolean isMultipleAllowed() {
        return Boolean.parseBoolean(properties.getProperty("upload.allow.multiple"));
    }
    
    public static boolean isAutoSave() {
        return Boolean.parseBoolean(properties.getProperty("upload.auto.save"));
    }
    
    public static String getProperty(String key) {
        return properties.getProperty(key);
    }
    
    public static String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }
    
    public static boolean isLoaded() {
        return loaded;
    }

       
}