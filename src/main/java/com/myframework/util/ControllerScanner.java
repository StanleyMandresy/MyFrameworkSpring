package com.myframework.util;

import com.myframework.annotation.Controller;
import com.myframework.annotation.Get;
import com.myframework.annotation.Post;
import com.myframework.annotation.Url;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.*;

public class ControllerScanner {

    public Map<String, Method> urlMethodMap = new HashMap<>();
    public Map<Class<?>, Object> controllerInstances = new HashMap<>();

    public List<Class<?>> scan() {
        List<Class<?>> result = new ArrayList<>();

        try {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            URL root = cl.getResource("");

            if (root == null) {
                System.out.println("⚠ Impossible de détecter la racine du classpath");
                return result;
            }

            File rootDir = new File(root.toURI());
            scanDirectory(rootDir, "", result);

        } catch (Exception e) {
            e.printStackTrace();
        }

        return result;
    }

    private void scanDirectory(File dir, String packageName, List<Class<?>> found) {

        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {

            if (file.isDirectory()) {
                String newPackage = packageName.isEmpty()
                        ? file.getName() + "."
                        : packageName + file.getName() + ".";
                scanDirectory(file, newPackage, found);

            } else if (file.getName().endsWith(".class")) {
                String className = file.getName().replace(".class", "");
                String fullClassName = packageName + className;

                try {
                    Class<?> clazz = Class.forName(fullClassName);

                    if (clazz.isAnnotationPresent(Controller.class)) {
                        System.out.println("✔ Controller détecté : " + fullClassName);
                        found.add(clazz);

                        
                        // Créer instance du controller
                        Object controllerInstance = clazz.getDeclaredConstructor().newInstance();
                        controllerInstances.put(clazz, controllerInstance);

                // Lire les méthodes @Url
               for (Method method : clazz.getDeclaredMethods()) {
                            String url = "";
                            
                            // Vérifier @Get
                            if (method.isAnnotationPresent(Get.class)) {
                                Get getAnnotation = method.getAnnotation(Get.class);
                                url = normalizePath(getAnnotation.value());
                                System.out.println("GET détecté: " + url + " → " + method.getName());
                            }
                            // Vérifier @Post  
                            else if (method.isAnnotationPresent(Post.class)) {
                                Post postAnnotation = method.getAnnotation(Post.class);
                                url = normalizePath(postAnnotation.value());
                                System.out.println("POST détecté: " + url + " → " + method.getName());
                            }
                            // Vérifier @Url (pour compatibilité)
                            else if (method.isAnnotationPresent(Url.class)) {
                                Url urlAnnotation = method.getAnnotation(Url.class);
                                url = normalizePath(urlAnnotation.value());
                                System.out.println("URL détecté: " + url + " → " + method.getName());
                            }
                            
                            if (!url.isEmpty()) {
                                // Combiner avec l'URL de la classe si présente
                                if (clazz.isAnnotationPresent(Url.class)) {
                                    Url classUrl = clazz.getAnnotation(Url.class);
                                    String classPath = normalizePath(classUrl.value());
                                    url = combineUrls(classPath, url);
                                }
                                
                                urlMethodMap.put(url, method);
                                System.out.println("Mapping: " + url + " → " + clazz.getSimpleName() + "." + method.getName());
                            }
                        }
                    }

                } catch (Exception ignored) {
                }
            }
        }
    }

    // Dans ControllerScanner.java
private String normalizePath(String path) {
    if (path == null || path.isEmpty()) {
        return "/";
    }
    
    // Ajouter un slash au début si absent
    if (!path.startsWith("/")) {
        path = "/" + path;
    }
    
    // Retirer le slash de fin si présent (sauf pour la racine)
    if (path.length() > 1 && path.endsWith("/")) {
        path = path.substring(0, path.length() - 1);
    }
    
    return path;
}

// Dans ControllerScanner.java
private String combineUrls(String classPath, String methodPath) {
    // Si pas d'URL de classe, retourner l'URL de méthode
    if (classPath == null || classPath.isEmpty() || classPath.equals("/")) {
        return methodPath;
    }
    
    // Si pas d'URL de méthode, retourner l'URL de classe
    if (methodPath == null || methodPath.isEmpty() || methodPath.equals("/")) {
        return classPath;
    }
    
    // Normaliser les URLs
    classPath = normalizePath(classPath);
    methodPath = normalizePath(methodPath);
    
    // Cas 1: URL de classe se termine par / et méthode commence par /
    // Ex: /users/ + /create → /users/create
    if (classPath.endsWith("/") && methodPath.startsWith("/")) {
        return classPath + methodPath.substring(1);
    }
    
    // Cas 2: Ni l'un ni l'autre n'a de slash entre les deux
    // Ex: /users + create → /users/create
    if (!classPath.endsWith("/") && !methodPath.startsWith("/")) {
        return classPath + "/" + methodPath;
    }
    
    
    return classPath + methodPath;
}
}
