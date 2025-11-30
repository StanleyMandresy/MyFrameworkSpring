package com.myframework.util;

import com.myframework.annotation.*;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class ControllerScanner {

    public List<Class<?>> scan() {
        List<Class<?>> result = new ArrayList<>();

        try {
            // Récupérer la racine du classpath (target/classes)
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
        for (File file : dir.listFiles()) {

            if (file.isDirectory()) {
                String newPackage = packageName + file.getName() + ".";
                scanDirectory(file, newPackage, found);

            } else if (file.getName().endsWith(".class")) {
                String className = file.getName().replace(".class", "");
                String fullClassName = packageName + className;

                try {
                    Class<?> clazz = Class.forName(fullClassName);

                    if (clazz.isAnnotationPresent(Controller.class)) {
                        System.out.println("✔ Controller détecté : " + fullClassName);
                        found.add(clazz);
                    }

                } catch (Exception ignored) {}
            }
        }
    }
}
