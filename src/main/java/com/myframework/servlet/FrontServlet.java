package com.myframework.servlet;

import java.io.*;
import java.lang.reflect.Method;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    // SPRINT 6 : Détection des URLs avec ID
    String matchedUrl = null;
    String extractedId = null;
    boolean isUrlWithId = false;
    
    if (urlMappings != null) {
        if (urlMappings.containsKey(cleanPath)) {
            matchedUrl = cleanPath;
        } else {
            matchedUrl = findUrlWithId(cleanPath, urlMappings.keySet());
            if (matchedUrl != null) {
                extractedId = extractIdFromUrl(cleanPath, matchedUrl);
                isUrlWithId = true;
                System.out.println("🎯 URL avec ID détectée: " + matchedUrl + " → ID: " + extractedId);
            }
        }
    }

    if (matchedUrl != null) {
        System.out.println("✅ Contrôleur trouvé: " + matchedUrl);
        
        try {
            Method method = urlMappings.get(matchedUrl);
            Object controllerInstance = controllerInstances.get(matchedUrl);
            
            // SPRINT : Préparer les paramètres de la méthode
            Object[] parameters = prepareMethodParameters(method, request, extractedId);
            
            // SPRINT 6 : Si URL avec ID, forcer l'affichage des infos avec ID
            if (isUrlWithId) {
                System.out.println("📌 Traitement spécial pour URL avec ID");
                request.setAttribute("id", extractedId);
                
                // Exécuter la méthode avec paramètres
                Object result = method.invoke(controllerInstance, parameters);
                
                // Afficher les informations avec ID
                displayMappingInfoWithId(cleanPath, urlClasses.get(matchedUrl), 
                                       method, extractedId, result, parameters, response);
                return;
            }
            
            // Sinon, traitement normal avec paramètres
            Object result = method.invoke(controllerInstance, parameters);
            
            if (result instanceof ModelView) {
                ModelView modelView = (ModelView) result;
                Map<String, Object> data = modelView.getData();        
                String viewName = modelView.getView();

                if (!viewName.endsWith(".jsp")) {
                    viewName += ".jsp";
                }
                
                for (Map.Entry<String, Object> entry : data.entrySet()) {
                    request.setAttribute(entry.getKey(), entry.getValue());
                }
                
                String viewPath = "/WEB-INF/views/" + viewName;
                System.out.println("🔄 Forward vers : " + viewPath);

                RequestDispatcher dispatcher = request.getRequestDispatcher(viewPath);
                dispatcher.forward(request, response);
                return;
            } else if (result instanceof String) {
    
    // Vérifier s'il y a des paramètres
    boolean hasUrlId = extractedId != null;  // ID dans l'URL (/salut/123)
    boolean hasQueryParams = request.getParameterNames().hasMoreElements();  // ?id=7&name=hehe
    boolean hasMethodParams = method.getParameterCount() > 0;  // Méthode a des paramètres
    
    System.out.println("📊 État paramètres - URL ID: " + hasUrlId + 
                      ", Query: " + hasQueryParams + 
                      ", Method params: " + hasMethodParams);
    
    if (hasUrlId || hasQueryParams || hasMethodParams) {
        // Afficher avec paramètres
        System.out.println("📋 Résultat String avec paramètres");
        
        if (hasUrlId) {
            // URL avec ID (/salut/123)
            displayMappingInfoWithId(matchedUrl, urlClasses.get(matchedUrl), method, 
                                   extractedId, result, parameters, response);
        } else {
            // URL avec paramètres de requête (/salut?id=7&name=hehe)
            displayResultWithParams(matchedUrl, urlClasses.get(matchedUrl), method, 
                                  (String) result, parameters, request, response);
        }
    } else {
        // Afficher Sprint 3 normal (sans paramètres)
        System.out.println("📋 Résultat String sans paramètres");
        displayMappingInfo(cleanPath, urlClasses.get(matchedUrl), method, response);
    }
    return;
}else {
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
            throw new ServletException("Erreur lors de l'exécution", e);
        }
    }

    System.out.println("➡️ Aucun contrôleur, recherche de fichiers...");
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
         int queryIndex = path.indexOf('?');
    if (queryIndex > -1) {
        path = path.substring(0, queryIndex);
        System.out.println("🔧 Chemin après retrait paramètres: " + path);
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
// SPRINT 6 : Chercher une URL qui correspond à un pattern avec ID
private String findUrlWithId(String requestedPath, Set<String> availableUrls) {
    // Format attendu: /motif/123 où motif est dans availableUrls
    String[] parts = requestedPath.split("/");
    
    if (parts.length >= 2) {
        // Reconstruire le motif sans le dernier segment (qui est l'ID)
        String basePath = "";
        for (int i = 1; i < parts.length - 1; i++) {
            basePath += "/" + parts[i];
        }
        
        if (basePath.isEmpty()) {
            basePath = "/";
        }
        
        System.out.println("🔍 Recherche motif: " + basePath + " pour URL: " + requestedPath);
        
        // Vérifier si le motif existe
        if (availableUrls.contains(basePath)) {
            // Vérifier si le dernier segment est un nombre (ID)
            String lastPart = parts[parts.length - 1];
            if (lastPart.matches("\\d+")) { // Vérifie si c'est un nombre
                System.out.println("✅ Motif trouvé: " + basePath + " avec ID: " + lastPart);
                return basePath;
            }
        }
    }
    
    return null;
}

// SPRINT 6 : Extraire l'ID de l'URL
private String extractIdFromUrl(String requestedPath, String matchedUrl) {
    String[] requestedParts = requestedPath.split("/");
    String[] matchedParts = matchedUrl.split("/");
    
    if (requestedParts.length == matchedParts.length + 1) {
        // Le dernier segment de requestedPath est l'ID
        return requestedParts[requestedParts.length - 1];
    }
    
    return null;
}

private void displayMappingInfoWithId(String url, Class<?> clazz, Method method, 
                                     String id, Object methodResult, 
                                     Object[] parameters, HttpServletResponse response) 
        throws IOException {
    
    response.setContentType("text/html;charset=UTF-8");
    PrintWriter out = response.getWriter();
    
    out.println("<!DOCTYPE html>");
    out.println("<html>");
    out.println("<head>");
    out.println("    <meta charset=\"UTF-8\">");
    out.println("    <title>URL avec paramètres - " + id + "</title>");
    out.println("    <style>");
    out.println("        body { font-family: Arial, sans-serif; margin: 40px; }");
    out.println("        .container { max-width: 800px; margin: 0 auto; }");
    out.println("        .id-box { color: #d63384; padding: 15px; background: #fff0f5; border: 1px solid #ffd0e0; }");
    out.println("        .info { padding: 15px; background: #f0f8ff; border: 1px solid #d0e0ff; margin-top: 20px; }");
    out.println("        .params { padding: 15px; background: #fff8e1; border: 1px solid #ffecb3; }");
    out.println("        table { width: 100%; border-collapse: collapse; margin: 10px 0; }");
    out.println("        th, td { padding: 10px; border: 1px solid #ddd; text-align: left; }");
    out.println("        th { background: #f5f5f5; }");
    out.println("    </style>");
    out.println("</head>");
    out.println("<body>");
    out.println("    <div class=\"container\">");
    out.println("    <h1>URL avec paramètres</h1>");
    
    out.println("    <div class=\"id-box\">");
    out.println("        <h2>ID extrait : " + id + "</h2>");
    out.println("        <p>URL : " + url + "</p>");
    out.println("    </div>");
    
    // Afficher les paramètres de la méthode
    out.println("    <div class=\"params\">");
    out.println("        <h3>Paramètres de la méthode :</h3>");
    out.println("        <table>");
    out.println("        <tr><th>Paramètre</th><th>Type</th><th>Valeur</th><th>Source</th></tr>");
    
    java.lang.reflect.Parameter[] methodParams = method.getParameters();
    for (int i = 0; i < methodParams.length; i++) {
        String paramName = methodParams[i].getName();
        String paramType = methodParams[i].getType().getSimpleName();
        String paramValue = parameters[i] != null ? parameters[i].toString() : "null";
        String source = "Injection";
        
        // Déterminer la source
        if (methodParams[i].isAnnotationPresent(com.myframework.annotation.Param.class)) {
            com.myframework.annotation.Param ann = methodParams[i].getAnnotation(com.myframework.annotation.Param.class);
            source = "Query @" + ann.value();
        } else if (methodParams[i].getType().equals(HttpServletRequest.class)) {
            source = "HttpServletRequest";
        } else if (id != null && methodParams[i].getType().equals(String.class)) {
            source = "URL ID";
        }
        
        out.println("        <tr>");
        out.println("            <td>" + paramName + "</td>");
        out.println("            <td>" + paramType + "</td>");
        out.println("            <td>" + paramValue + "</td>");
        out.println("            <td>" + source + "</td>");
        out.println("        </tr>");
    }
    
    out.println("        </table>");
    out.println("    </div>");
    
    out.println("    <div class=\"info\">");
    out.println("        <h3>Informations du contrôleur :</h3>");
    out.println("        <table>");
    out.println("        <tr><th>Élément</th><th>Valeur</th></tr>");
    out.println("        <tr><td>Controller</td><td>" + clazz.getSimpleName() + "</td></tr>");
    out.println("        <tr><td>Méthode</td><td>" + method.getName() + "()</td></tr>");
    out.println("        <tr><td>Type retour</td><td>" + method.getReturnType().getSimpleName() + "</td></tr>");
    out.println("        </table>");
    out.println("    </div>");
    
    out.println("    </div>");
    out.println("</body>");
    out.println("</html>");
}
private Object[] prepareMethodParameters(Method method, HttpServletRequest request, String extractedId) {
    Class<?>[] paramTypes = method.getParameterTypes();
    java.lang.reflect.Parameter[] params = method.getParameters();
    Object[] arguments = new Object[paramTypes.length];
    
    System.out.println("🔧 Préparation des paramètres pour " + method.getName());
    
    for (int i = 0; i < paramTypes.length; i++) {
        Class<?> paramType = paramTypes[i];
        java.lang.reflect.Parameter param = params[i];
        
        // Vérifier si le paramètre a l'annotation @Param
        if (param.isAnnotationPresent(com.myframework.annotation.Param.class)) {
            com.myframework.annotation.Param paramAnnotation = 
                param.getAnnotation(com.myframework.annotation.Param.class);
            String paramName = paramAnnotation.value();
            
            // Récupérer la valeur du paramètre
            String paramValue = request.getParameter(paramName);
            
            System.out.println("   - Paramètre @" + paramName + " (" + paramType.getSimpleName() + ") = " + paramValue);
            
            // Convertir selon le type
            arguments[i] = convertParameter(paramValue, paramType);
        }
        // Vérifier si c'est HttpServletRequest
        else if (paramType.equals(HttpServletRequest.class)) {
            arguments[i] = request;
            System.out.println("   - HttpServletRequest injecté");
        }
        // Vérifier si c'est HttpServletResponse
        else if (paramType.equals(HttpServletResponse.class)) {
            // Note: On ne peut pas injecter response ici car besoin de la passer plus tard
            arguments[i] = null;
            System.out.println("   - HttpServletResponse (non injectable directement)");
        }
        // Si c'est l'ID extrait de l'URL
        else if (extractedId != null && paramType.equals(String.class)) {
            arguments[i] = extractedId;
            System.out.println("   - ID de l'URL injecté: " + extractedId);
        }
        // Autres cas
        else {
            arguments[i] = null;
            System.out.println("   - Paramètre non injecté: " + paramType.getSimpleName());
        }
    }
    
    return arguments;
}

// Méthode utilitaire pour convertir les paramètres
private Object convertParameter(String value, Class<?> targetType) {
    if (value == null) return null;
    
    try {
        if (targetType.equals(String.class)) {
            return value;
        } else if (targetType.equals(Integer.class) || targetType.equals(int.class)) {
            return Integer.parseInt(value);
        } else if (targetType.equals(Long.class) || targetType.equals(long.class)) {
            return Long.parseLong(value);
        } else if (targetType.equals(Double.class) || targetType.equals(double.class)) {
            return Double.parseDouble(value);
        } else if (targetType.equals(Boolean.class) || targetType.equals(boolean.class)) {
            return Boolean.parseBoolean(value);
        }
    } catch (NumberFormatException e) {
        return null;
    }
    
    return value;
}
private void displayResultWithParams(String url, Class<?> clazz, Method method, 
                                    String result, Object[] parameters,
                                    HttpServletRequest request, HttpServletResponse response) 
        throws IOException {
    
    response.setContentType("text/html;charset=UTF-8");
    PrintWriter out = response.getWriter();
    
    out.println("<!DOCTYPE html>");
    out.println("<html>");
    out.println("<head>");
    out.println("    <meta charset=\"UTF-8\">");
    out.println("    <title>Avec paramètres</title>");
    out.println("    <style>");
    out.println("        body { font-family: Arial, sans-serif; margin: 40px; }");
    out.println("        .container { max-width: 800px; margin: 0 auto; }");
    out.println("        .param-box { padding: 15px; background: #f0f8ff; border: 1px solid #d0e0ff; }");
    out.println("        .result-box { padding: 15px; background: #f0fff0; border: 1px solid #d0ffd0; margin-top: 20px; }");
    out.println("        table { width: 100%; border-collapse: collapse; margin: 10px 0; }");
    out.println("        th, td { padding: 10px; border: 1px solid #ddd; }");
    out.println("    </style>");
    out.println("</head>");
    out.println("<body>");
    out.println("    <div class=\"container\">");
    out.println("    <h1>✅ Exécution avec paramètres</h1>");
    
    // Paramètres
    out.println("    <div class=\"param-box\">");
    out.println("        <h3>📋 Paramètres :</h3>");
    out.println("        <table>");
    out.println("        <tr><th>Nom</th><th>Valeur</th><th>Source</th></tr>");
    
    java.lang.reflect.Parameter[] methodParams = method.getParameters();
    for (int i = 0; i < methodParams.length; i++) {
        String paramValue = parameters[i] != null ? parameters[i].toString() : "null";
        String source = "Direct";
        
        if (methodParams[i].isAnnotationPresent(com.myframework.annotation.Param.class)) {
            com.myframework.annotation.Param ann = methodParams[i].getAnnotation(com.myframework.annotation.Param.class);
            source = "Query: " + ann.value();
        }
        
        out.println("        <tr>");
        out.println("            <td>" + methodParams[i].getName() + "</td>");
        out.println("            <td>" + paramValue + "</td>");
        out.println("            <td>" + source + "</td>");
        out.println("        </tr>");
    }
    
    // Afficher aussi les paramètres bruts de la requête
    Enumeration<String> reqParams = request.getParameterNames();
    while (reqParams.hasMoreElements()) {
        String paramName = reqParams.nextElement();
        String paramValue = request.getParameter(paramName);
        out.println("        <tr>");
        out.println("            <td>" + paramName + "</td>");
        out.println("            <td>" + paramValue + "</td>");
        out.println("            <td>Requête HTTP</td>");
        out.println("        </tr>");
    }
    
    out.println("        </table>");
    out.println("    </div>");
    
    // Résultat
    out.println("    <div class=\"result-box\">");
    out.println("        <h3>📝 Résultat :</h3>");
    out.println("        <p style='font-size: 18px;'>" + result + "</p>");
    out.println("    </div>");
    
    // Informations contrôleur
    out.println("    <div class=\"param-box\">");
    out.println("        <h3>ℹ️ Informations :</h3>");
    out.println("        <p>URL : " + url + "</p>");
    out.println("        <p>Contrôleur : " + clazz.getSimpleName() + "</p>");
    out.println("        <p>Méthode : " + method.getName() + "()</p>");
    out.println("    </div>");
    
    out.println("    </div>");
    out.println("</body>");
    out.println("</html>");
}
}