package com.myframework.servlet;

import java.io.*;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.myframework.util.ControllerScanner;
import com.myframework.annotation.Controller;
import com.myframework.annotation.Url;
import com.myframework.core.ModelView;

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
        Map<String, Object> controllerInstances = new HashMap<>();

        for (Class<?> clazz : controllers) {
            try {
                // Créer une instance du contrôleur
                Object instance = clazz.getDeclaredConstructor().newInstance();
                
                // Parcourir toutes les méthodes annotées @Url
                for (Method method : clazz.getDeclaredMethods()) {
                    if (method.isAnnotationPresent(com.myframework.annotation.Url.class)) {
                        com.myframework.annotation.Url annotation = method.getAnnotation(com.myframework.annotation.Url.class);
                        String url = normalizePath(annotation.value()).toLowerCase();
                        
                        urlMappings.put(url, method);
                        urlClasses.put(url, clazz);
                        controllerInstances.put(url, instance);
                        
                        System.out.println("📌 Mapping : " + url + " → " + 
                            clazz.getSimpleName() + "." + method.getName());
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // Stocker dans le ServletContext
        getServletContext().setAttribute("urlMappings", urlMappings);
        getServletContext().setAttribute("urlClasses", urlClasses);
        getServletContext().setAttribute("controllerInstances", controllerInstances);

        System.out.println("✅ Sprint 4 - Initialisation terminée : " + urlMappings.size() + " URLs mappées");
    }

    @Override
protected void service(HttpServletRequest request, HttpServletResponse response)
        throws ServletException, IOException {

    String path = request.getPathInfo(); 
    if (path == null || path.equals("/") || path.isEmpty()) {
        path = "/index";
    }

    String cleanPath = normalizePath(path);
    System.out.println("🔍 URL demandée: " + cleanPath);
    
    // Récupérer les mappings
    @SuppressWarnings("unchecked")
    Map<String, Method> urlMappings = (Map<String, Method>) getServletContext().getAttribute("urlMappings");
    @SuppressWarnings("unchecked")
    Map<String, Class<?>> urlClasses = (Map<String, Class<?>>) getServletContext().getAttribute("urlClasses");
    @SuppressWarnings("unchecked")
    Map<String, Object> controllerInstances = (Map<String, Object>) getServletContext().getAttribute("controllerInstances");

    // VÉRIFIER SI C'EST UNE URL MAPPÉE
    if (urlMappings != null && urlMappings.containsKey(cleanPath)) {
        System.out.println("✅ Contrôleur trouvé, exécution...");
        
        try {
            // Récupérer les éléments nécessaires
            Method method = urlMappings.get(cleanPath);
            Object controllerInstance = controllerInstances.get(cleanPath);
            
            // Exécuter la méthode du contrôleur
            Object result = method.invoke(controllerInstance);
           if (result instanceof ModelView) {
    ModelView modelView = (ModelView) result;

    String viewName = modelView.getView();
     Map<String, Object> data = modelView.getData();

     for (Map.Entry<String, Object> entry : data.entrySet()) {
                    request.setAttribute(entry.getKey(), entry.getValue());
                    System.out.println("   - " + entry.getKey() + " = " + entry.getValue());
    }

    // Ajouter automatiquement .jsp si absent
    if (!viewName.endsWith(".jsp")) {
        viewName += ".jsp";
    }

    // Construire le chemin complet vers WEB-INF/view/
    String viewPath = "/WEB-INF/views/" + viewName;

    System.out.println("🔄 Forward vers : " + viewPath);

    RequestDispatcher dispatcher = request.getRequestDispatcher(viewPath);
    dispatcher.forward(request, response);
    return;
} 
            // SPRINT 4 : Gérer le retour ModelView
           else if (result instanceof String) {
                // SPRINT 3 : Afficher le mapping (comportement précédent)
                System.out.println("📋 Sprint 3 - String retourné, affichage mapping");
                displayMappingInfo(cleanPath, urlClasses.get(cleanPath), method, response);
                return;
                
            } else {
                // Autre type de retour
                response.setContentType("text/html");
                PrintWriter out = response.getWriter();
                out.println("<html><body>");
                out.println("<h1>Résultat du contrôleur</h1>");
                out.println("<p>Type retour: " + result.getClass().getSimpleName() + "</p>");
                out.println("<p>Valeur: " + result + "</p>");
                out.println("</body></html>");
                return;
            }
            
        } catch (Exception e) {
            throw new ServletException("Erreur lors de l'exécution du contrôleur", e);
        }
    }

    System.out.println("➡️ Aucun contrôleur, recherche de fichiers...");
    
    // SPRINT 1: Chercher les fichiers HTML (uniquement si pas de contrôleur)
    handleStaticFiles(cleanPath, request, response);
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
        if (clean.endsWith("/") && clean.length() > 1) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean;
    }

  
private boolean serveFromResources(String cleanPath, HttpServletRequest request, HttpServletResponse response) {
    try {
        // Ne modifier le chemin QUE si ce n'est ni .html ni .jsp
        String resourcePath;
        if (cleanPath.endsWith(".html") || cleanPath.endsWith(".jsp")) {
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
        // Ne modifier le chemin QUE si ce n'est ni .html ni .jsp
        String webappPath;
        if (cleanPath.endsWith(".html") || cleanPath.endsWith(".jsp")) {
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
   private void handleStaticFiles(String cleanPath, HttpServletRequest request, HttpServletResponse response) 
    throws IOException, ServletException {

    // Extraire le chemin sans le slash initial pour les fichiers
    String filePath = cleanPath.startsWith("/") ? cleanPath.substring(1) : cleanPath;
    
    System.out.println("📁 Recherche fichier statique pour: " + filePath);
     if (filePath.toLowerCase().startsWith("web-inf")) {
        System.out.println("⛔ Tentative d'accès direct à WEB-INF bloquée");
        response.sendError(404);
        return;
    }
    
    if (filePath.endsWith(".jsp")) {
        System.out.println("🔄 Forward direct vers JSP: " + filePath);
        RequestDispatcher dispatcher = request.getRequestDispatcher("/" + filePath);
        if (dispatcher != null) {
            dispatcher.forward(request, response);
            return;
        }
    }
    
    // 2. Chercher dans les ressources (/pages/)
    if (serveFromResources(filePath, request, response)) {
        return;
    }
    
    // 3. Chercher dans webapp
    if (serveFromWebapp(filePath, request, response)) {
        return;
    }
    
    // 4. Si rien trouvé
    System.out.println("❌ Fichier non trouvé: " + filePath);
    serveDynamicContent(filePath, response);
}
}