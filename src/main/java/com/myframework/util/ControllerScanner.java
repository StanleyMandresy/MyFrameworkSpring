package com.myframework.util;

import com.myframework.annotation.Controller;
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
                for (Method m : clazz.getDeclaredMethods()) {
                    if (m.isAnnotationPresent(Url.class)) {
                        Url annotation = m.getAnnotation(Url.class);
                        String url = annotation.value();

                        System.out.println(" → URL détectée : " + url + " → Méthode : " + m.getName());

                        urlMethodMap.put(url, m);
                    }
                 }
                    }

                } catch (Exception ignored) {
                }
            }
        }
    }
}
