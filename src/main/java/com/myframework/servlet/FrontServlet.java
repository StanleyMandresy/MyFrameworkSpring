package com.myframework.servlet;

import java.io.*;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.myframework.util.ControllerScanner;
import com.myframework.annotation.Controller;
import com.myframework.annotation.Url;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

public class FrontServlet extends HttpServlet {
    
    @Override
    public void init() throws ServletException {
        super.init();

        ControllerScanner scanner = new ControllerScanner();
        List<Class<?>> controllers = scanner.scan();

        // Créer le mapping URL -> {classe, méthode}
        Map<String, Method> urlMappings = new HashMap<>();
        Map<String, Class<?>> urlClasses = new HashMap<>();

        for (Class<?> clazz : controllers) {
            // Parcourir toutes les méthodes annotées @Url
            for (Method method : clazz.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Url.class)) {
                    Url annotation = method.getAnnotation(Url.class);
                    String url = normalizePath(annotation.value()).toLowerCase();
                    
                    urlMappings.put(url, method);
                    urlClasses.put(url, clazz);
                    
                    System.out.println("📌 Mapping : " + url + " → " + 
                        clazz.getSimpleName() + "." + method.getName());
                }
            }
        }

        // Stocker dans le ServletContext
        getServletContext().setAttribute("urlMappings", urlMappings);
        getServletContext().setAttribute("urlClasses", urlClasses);

        System.out.println("✅ Initialisation terminée : " + urlMappings.size() + " URLs mappées");
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("text/html");
       
        String path = request.getPathInfo(); 
        if (path == null || path.equals("/") || path.isEmpty()) {
            path = "/index";
        }

        // Normaliser le chemin (comme dans l'ancien code)
        String cleanPath = normalizePath(path).toLowerCase();
        System.out.println("🔍 URL demandée: " + cleanPath);
        
        // Récupérer les mappings
        @SuppressWarnings("unchecked")
        Map<String, Method> urlMappings = (Map<String, Method>) getServletContext().getAttribute("urlMappings");
        @SuppressWarnings("unchecked")
        Map<String, Class<?>> urlClasses = (Map<String, Class<?>>) getServletContext().getAttribute("urlClasses");

        // DEBUG: Afficher toutes les URLs disponibles
        if (urlMappings != null) {
            System.out.println("📋 URLs disponibles: " + urlMappings.keySet());
        }

        // VÉRIFIER D'ABORD SI C'EST UNE URL MAPPÉE
        if (urlMappings != null && urlMappings.containsKey(cleanPath)) {
            System.out.println("✅ URL trouvée dans les contrôleurs!");
            displayMappingInfo(cleanPath, urlClasses.get(cleanPath), urlMappings.get(cleanPath), response);
            return; // IMPORTANT: sortir immédiatement
        }

        System.out.println("➡️ Aucun contrôleur, recherche de fichiers...");
        
        // SPRINT 1: Chercher les fichiers HTML
        // Note: passer cleanPath sans le premier slash pour les fichiers
        String filePath = cleanPath.startsWith("/") ? cleanPath.substring(1) : cleanPath;
        
        if (serveFromResources(filePath, request, response)) {
            return;
        }
     
        if (serveFromWebapp(filePath, request, response)) {
            return;
        }
      
        serveDynamicContent(filePath, response);
    }

    // NOUVELLE MÉTHODE POUR AFFICHER LES INFORMATIONS
    private void displayMappingInfo(String url, Class<?> clazz, Method method, HttpServletResponse response) 
            throws IOException {
        
        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html>");
        out.println("<head>");
        out.println("    <title>SPRINT 3 - Mapping Controller</title>");
        out.println("    <style>");
        out.println("        body { font-family: Arial, sans-serif; margin: 40px; }");
        out.println("        .container { max-width: 800px; margin: 0 auto; }");
        out.println("        .success { color: green; padding: 15px; background: #f0fff0; border: 1px solid #d0ffd0; border-radius: 5px; }");
        out.println("        .info { padding: 15px; background: #f0f8ff; border: 1px solid #d0e0ff; border-radius: 5px; }");
        out.println("        table { width: 100%; border-collapse: collapse; margin: 20px 0; }");
        out.println("        th, td { padding: 12px; border: 1px solid #ddd; text-align: left; }");
        out.println("        th { background: #f5f5f5; }");
        out.println("        .url { font-weight: bold; color: #0066cc; }");
        out.println("    </style>");
        out.println("</head>");
        out.println("<body>");
        out.println("    <div class=\"container\">");
        out.println("    <h1>SPRINT 3 - FrontServlet</h1>");
        
        out.println("    <div class=\"success\">");
        out.println("        ✅ <strong>URL mappée trouvée !</strong>");
        out.println("        <p>L'URL <span class=\"url\">" + url + "</span> est associée à un contrôleur.</p>");
        out.println("    </div>");
        
        out.println("    <div class=\"info\">");
        out.println("        <h2>Informations de mapping :</h2>");
        out.println("        <table>");
        out.println("        <tr><th>Clé</th><th>Valeur</th></tr>");
        out.println("        <tr><td>URL</td><td>" + url + "</td></tr>");
        out.println("        <tr><td>Classe Controller</td><td>" + clazz.getName() + "</td></tr>");
        out.println("        <tr><td>Méthode</td><td>" + method.getName() + "()</td></tr>");
        
        // Afficher les paramètres de la méthode
        Class<?>[] params = method.getParameterTypes();
        out.println("        <tr><td>Paramètres</td><td>");
        if (params.length == 0) {
            out.println("Aucun");
        } else {
            for (int i = 0; i < params.length; i++) {
                out.print(params[i].getSimpleName());
                if (i < params.length - 1) out.print(", ");
            }
        }
        out.println("</td></tr>");
        out.println("        <tr><td>Type de retour</td><td>" + method.getReturnType().getSimpleName() + "</td></tr>");
        
        out.println("        </table>");
        // Afficher toutes les URLs mappées
        @SuppressWarnings("unchecked")
        Map<String, Method> allMappings = (Map<String, Method>) getServletContext().getAttribute("urlMappings");
        @SuppressWarnings("unchecked")
        Map<String, Class<?>> allClasses = (Map<String, Class<?>>) getServletContext().getAttribute("urlClasses");
        
        if (allMappings != null && !allMappings.isEmpty()) {
            out.println("    <div class=\"info\">");
            out.println("        <h3>Toutes les URLs mappées :</h3>");
            out.println("        <ul>");
            for (String mappedUrl : allMappings.keySet()) {
                Class<?> mappedClass = allClasses.get(mappedUrl);
                Method mappedMethod = allMappings.get(mappedUrl);
                String current = mappedUrl.equals(url) ? " <strong>(actuelle)</strong>" : "";
                out.println("        <li><a href=\"" + mappedUrl + "\">" + mappedUrl + "</a>" + 
                    current + " → " + mappedClass.getSimpleName() + "." + 
                    mappedMethod.getName() + "()</li>");
            }
            out.println("        </ul>");
            out.println("    </div>");
        }
        
        out.println("    </div>");
        out.println("</body>");
        out.println("</html>");
    }

    // CORRECTION DE normalizePath() pour garder le slash initial
    private String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        String clean = path.startsWith("/") ? path : "/" + path;
        // Supprimer le slash de fin si présent
        if (clean.endsWith("/") && clean.length() > 1) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean;
    }

    private boolean serveFromResources(String cleanPath, HttpServletRequest request, HttpServletResponse response) {
        try {
            // Ne pas ajouter .html si le chemin se termine déjà par .html
            String resourcePath;
            if (cleanPath.endsWith(".html")) {
                resourcePath = "/pages/" + cleanPath;
            } else {
                resourcePath = "/pages/" + cleanPath + ".html";
            }
            
            InputStream resourceStream = getClass().getClassLoader().getResourceAsStream(resourcePath);
            
            if (resourceStream != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(resourceStream));
                PrintWriter out = response.getWriter();
                
                String line;
                while ((line = reader.readLine()) != null) {
                    out.println(line);
                }
                
                reader.close();
                resourceStream.close();
                return true;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return false;
    }

    private boolean serveFromWebapp(String cleanPath, HttpServletRequest request, HttpServletResponse response) {
        try {
            // Ne pas ajouter .html si le chemin se termine déjà par .html
            String webappPath;
            if (cleanPath.endsWith(".html")) {
                webappPath = "/" + cleanPath;
            } else {
                webappPath = "/" + cleanPath + ".html";
            }
            
            RequestDispatcher dispatcher = request.getRequestDispatcher(webappPath);
            
            if (dispatcher != null) {
                dispatcher.forward(request, response);
                return true;
            }
        } catch (Exception e) {
            // Silencieux
        }
        return false;
    }

    private void serveDynamicContent(String cleanPath, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html>");
        out.println("<head>");
        out.println("    <title>Page Dynamique - " + cleanPath + "</title>");
        out.println("</head>");
        out.println("<body>");
        out.println("    <h1>Page : " + cleanPath + "</h1>");
       
        out.println("    <p>Le fichier " + cleanPath + ".html n'a pas été trouvé </p>");
        out.println("</body>");
        out.println("</html>");
    }
}