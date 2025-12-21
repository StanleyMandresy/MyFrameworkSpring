package com.myframework.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;
import jakarta.servlet.ServletException;
import java.lang.reflect.Parameter;
import com.myframework.annotation.FileParam;
import java.io.*;
import java.util.*;

import javax.naming.InitialContext;

public class FileUploadHandler {



 
    
    /**
     * Gère l'injection des paramètres fichiers
     */
    public static Object handleFileParameter(Parameter param, Class<?> paramType, 
                                           HttpServletRequest request) {
        
        System.out.println("  [FileUploadHandler] Type paramètre: " + paramType.getSimpleName());
        
        try {
            // Vérifier si c'est une requête multipart
            if (!isMultipartRequest(request)) {
                System.out.println("  → Pas une requête multipart");
                return createEmptyResult(paramType);
            }
            
            // CAS 1: Map<String, byte[]> 
            if (Map.class.isAssignableFrom(paramType)) {
                return handleMapType(param, request);
            }
            
            // CAS 2: byte[] simple
            if (paramType.equals(byte[].class)) {
                return handleByteArrayType(param, request);
            }
            
            // CAS 3: byte[][] multiple
            if (paramType.equals(byte[][].class)) {
                return handleByteArrayArrayType(param, request);
            }
            
            // CAS 4: List<byte[]> 
            if (paramType.equals(List.class)) {
                return handleListType(param, request);
            }
            
            System.err.println("  → Type non supporté: " + paramType.getName());
            
        } catch (Exception e) {
            System.err.println("  → Erreur upload: " + e.getMessage());
            e.printStackTrace();
        }
        
        return createEmptyResult(paramType);
    }
    
    /**
     * Gère Map<String, byte[]> 
     */
    private static Object handleMapType(Parameter param, HttpServletRequest request) 
            throws IOException, ServletException {
        
        System.out.println("  → Traitement Map<String, byte[]>");
        
        // Avec @FileParam spécifique
        if (param.isAnnotationPresent(FileParam.class)) {
            String paramName = param.getAnnotation(FileParam.class).value();
            
            if (!paramName.isEmpty()) {
                System.out.println("    → Avec @FileParam(\"" + paramName + "\")");
                return getFilesForParam(request, paramName);
            }
        }
        
        // Map de tous les fichiers
        System.out.println("    → Tous les fichiers");
        return getAllFiles(request);
    }
    
    /**
     * Gère byte[] simple
     */
    private static Object handleByteArrayType(Parameter param, HttpServletRequest request) 
            throws IOException, ServletException {
        
        if (!param.isAnnotationPresent(FileParam.class)) {
            System.err.println("  → byte[] nécessite @FileParam");
            return null;
        }
        
        String paramName = param.getAnnotation(FileParam.class).value();
        System.out.println("  → @FileParam(\"" + paramName + "\") byte[]");
        
        Part part = request.getPart(paramName);
        if (part != null && part.getSize() > 0) {
            System.out.println("    → Fichier: " + part.getSubmittedFileName());
            return readPartContent(part);
        }
        
        return null;
    }
    
    /**
     * Gère byte[][] multiple
     */
    private static Object handleByteArrayArrayType(Parameter param, HttpServletRequest request) 
            throws IOException, ServletException {
        
        if (!param.isAnnotationPresent(FileParam.class)) {
            System.err.println("  → byte[][] nécessite @FileParam");
            return new byte[0][];
        }
        
        String paramName = param.getAnnotation(FileParam.class).value();
        System.out.println("  → @FileParam(\"" + paramName + "\") byte[][]");
        
        List<byte[]> files = new ArrayList<>();
        
        // Récupérer toutes les parties avec ce nom
        for (Part part : request.getParts()) {
            if (part.getName().equals(paramName) && 
                part.getSubmittedFileName() != null && 
                part.getSize() > 0) {
                
                System.out.println("    → Fichier: " + part.getSubmittedFileName());
                files.add(readPartContent(part));
            }
        }
        
        // Convertir en byte[][]
        byte[][] result = new byte[files.size()][];
        for (int i = 0; i < files.size(); i++) {
            result[i] = files.get(i);
        }
        
        return result;
    }
    
    /**
     * Gère List<byte[]> 
     */
    private static Object handleListType(Parameter param, HttpServletRequest request) 
            throws IOException, ServletException {
        
        if (!param.isAnnotationPresent(FileParam.class)) {
            System.err.println("  → List<byte[]> nécessite @FileParam");
            return new ArrayList<byte[]>();
        }
        
        String paramName = param.getAnnotation(FileParam.class).value();
        System.out.println("  → @FileParam(\"" + paramName + "\") List<byte[]>");
        
        List<byte[]> files = new ArrayList<>();
        
        for (Part part : request.getParts()) {
            if (part.getName().equals(paramName) && 
                part.getSubmittedFileName() != null && 
                part.getSize() > 0) {
                
                System.out.println("    → Fichier: " + part.getSubmittedFileName());
                files.add(readPartContent(part));
            }
        }
        
        return files;
    }
    
    // ========== METHODES UTILITAIRES ==========
    
    private static boolean isMultipartRequest(HttpServletRequest request) {
        String contentType = request.getContentType();
        return contentType != null && 
               contentType.toLowerCase().startsWith("multipart/form-data");
    }
    
    private static Map<String, byte[]> getAllFiles(HttpServletRequest request) 
            throws IOException, ServletException {
        
        Map<String, byte[]> files = new HashMap<>();
        
        for (Part part : request.getParts()) {
            if (part.getSubmittedFileName() != null && part.getSize() > 0) {
                files.put(part.getName(), readPartContent(part));
            }
        }
        
        System.out.println("    → " + files.size() + " fichiers trouvés");
        return files;
    }
    
    private static Map<String, byte[]> getFilesForParam(HttpServletRequest request, String paramName) 
            throws IOException, ServletException {
        
        Map<String, byte[]> files = new HashMap<>();
        
        for (Part part : request.getParts()) {
            if (part.getName().equals(paramName) && 
                part.getSubmittedFileName() != null && 
                part.getSize() > 0) {
                
                files.put(paramName, readPartContent(part));
            }
        }
        
        System.out.println("    → " + files.size() + " fichiers pour '" + paramName + "'");
        return files;
    }
    
    private static byte[] readPartContent(Part part) throws IOException {
        try (InputStream input = part.getInputStream();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
            
            return output.toByteArray();
        }
    }
    
    private static Object createEmptyResult(Class<?> paramType) {
        if (Map.class.isAssignableFrom(paramType)) {
            return new HashMap<String, byte[]>();
        } else if (paramType.equals(byte[].class)) {
            return null;
        } else if (paramType.equals(byte[][].class)) {
            return new byte[0][];
        } else if (paramType.equals(List.class)) {
            return new ArrayList<byte[]>();
        }
        return null;
    }
    
    // ========== METHODES PUBLIQUES STATIQUES ==========
    
    /**
     * Sauvegarde tous les fichiers uploadés
     */
    public static Map<String, String> saveAllFiles(HttpServletRequest request, String uploadDir) 
            throws IOException, ServletException {
        
        Map<String, String> savedPaths = new HashMap<>();
        
        if (!isMultipartRequest(request)) {
            return savedPaths;
        }
        
        // Créer le dossier
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        
        for (Part part : request.getParts()) {
            if (part.getSubmittedFileName() != null && part.getSize() > 0) {
                String fileName = part.getSubmittedFileName();
                if (fileName == null || fileName.isEmpty()) {
                    continue;
                }
                
                // Générer un nom unique
                String uniqueName = generateUniqueFileName(fileName);
                File file = new File(dir, uniqueName);
                
                // Sauvegarder
                try (InputStream input = part.getInputStream();
                     OutputStream output = new FileOutputStream(file)) {
                    
                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = input.read(buffer)) != -1) {
                        output.write(buffer, 0, bytesRead);
                    }
                }
                
                savedPaths.put(part.getName(), file.getAbsolutePath());
                System.out.println("  → Fichier sauvegardé: " + file.getAbsolutePath());
            }
        }
        
        return savedPaths;
    }
    
    /**
     * Récupère les informations d'un fichier uploadé
     */
    public static FileInfo getFileInfo(HttpServletRequest request, String paramName) 
            throws IOException, ServletException {
        
        if (!isMultipartRequest(request)) {
            return null;
        }
        
        Part part = request.getPart(paramName);
        if (part != null && part.getSize() > 0) {
            return new FileInfo(
                part.getSubmittedFileName(),
                part.getContentType(),
                part.getSize(),
                readPartContent(part)
            );
        }
        
        return null;
    }

    public static Map<String, String> saveFilesPermanently(Map<String, byte[]> fichiers) {
    Map<String, String> savedPaths = new HashMap<>();
    
    if (fichiers == null || fichiers.isEmpty()) {
        return savedPaths;
    }
    
    try {
 
        String uploadDir = getUploadDirectory();
        System.out.println("Dossier upload: " + uploadDir);
        
        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        
        // Sauvegarder chaque fichier
        for (Map.Entry<String, byte[]> entry : fichiers.entrySet()) {
            String paramName = entry.getKey();
            byte[] fileBytes = entry.getValue();
            
            if (fileBytes != null && fileBytes.length > 0) {
                // Générer un nom de fichier unique
                String fileName = "upload_" + System.currentTimeMillis() + "_" + 
                                 UUID.randomUUID().toString().substring(0, 8) + ".dat";
                
                File file = new File(dir, fileName);
                
                // Écrire les bytes dans le fichier
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(fileBytes);
                }
                
                savedPaths.put(paramName, file.getAbsolutePath());
                System.out.println("✓ Fichier " + paramName + " sauvegardé: " + file.getAbsolutePath());
            }
        }
        
    } catch (Exception e) {
        System.err.println("Erreur sauvegarde fichiers: " + e.getMessage());
        e.printStackTrace();
    }
    
    return savedPaths;
}

private static String getUploadDirectory() {
    // Essayer plusieurs emplacements
    String[] possibleDirs = {
        "C:/uploads",                          // Windows
        "/var/uploads",                        // Linux
        "/tmp/uploads",                        // Linux temp
        System.getProperty("user.home") + "/uploads", // Home directory
        "uploads"                              // Relatif à l'application
    };
    
    for (String dir : possibleDirs) {
        File file = new File(dir);
        if (file.exists() || file.mkdirs()) {
            return dir;
        }
    }
    
    // Fallback: dossier temporaire
    return System.getProperty("java.io.tmpdir") + "/uploads";
}
    private static String generateUniqueFileName(String originalName) {
        String baseName = originalName;
        String extension = "";
        
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = originalName.substring(0, dotIndex);
            extension = originalName.substring(dotIndex);
        }
        
        return baseName + "_" + System.currentTimeMillis() + "_" + 
               UUID.randomUUID().toString().substring(0, 8) + extension;
    }
    
    // ========== CLASSE INTERNE FileInfo ==========
    
    public static class FileInfo {
        private String name;
        private String contentType;
        private long size;
        private byte[] content;
        
        public FileInfo(String name, String contentType, long size, byte[] content) {
            this.name = name;
            this.contentType = contentType;
            this.size = size;
            this.content = content;
        }
        
        public String getName() { return name; }
        public String getContentType() { return contentType; }
        public long getSize() { return size; }
        public byte[] getContent() { return content; }
        
        @Override
        public String toString() {
            return "FileInfo[name=" + name + ", type=" + contentType + 
                   ", size=" + size + " bytes]";
        }
    }
}