package com.myframework.servlet;

import java.io.*;
import java.lang.reflect.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.myframework.util.ControllerScanner;
import com.myframework.util.FileUploadHandler;
import com.myframework.util.JsonUtil;
import com.myframework.util.UploadConfig;
import com.myframework.util.SessionManager;
import com.myframework.core.ModelView;
import com.myframework.annotation.Json;
import com.myframework.annotation.Session;

import jakarta.servlet.*;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.*;



@MultipartConfig
public class FrontServlet extends HttpServlet {
    
    private static final String SESSION_COOKIE_NAME = "MYFRAMEWORK_SESSION";
    
    @Override
    public void init() throws ServletException {
        super.init();
        configureMultipart();
        
    
        initializeControllers();
    }

    private void configureMultipart() {
    jakarta.servlet.MultipartConfigElement multipartConfig = 
        new jakarta.servlet.MultipartConfigElement(
            "",
            UploadConfig.getMaxFileSize(),
            UploadConfig.getMaxRequestSize(),
            UploadConfig.getFileSizeThreshold()
      
        );
    
  
    try {
        
        java.lang.reflect.Method method = getClass().getMethod("setMultipartConfig", 
            jakarta.servlet.MultipartConfigElement.class);
        method.invoke(this, multipartConfig);
    } catch (NoSuchMethodException e) {
        System.out.println("Méthode setMultipartConfig non disponible, " +
                         "l'annotation @MultipartConfig sera utilisée");
    } catch (Exception e) {
        e.printStackTrace();
    }
  }

    private void initializeControllers() {
        ControllerScanner scanner = new ControllerScanner();
        List<Class<?>> controllers = scanner.scan();

        // Changement: Map avec List pour supporter plusieurs méthodes par URL
        Map<String, List<HttpMethodMapping>> urlMappings = new HashMap<>();
        Map<String, Class<?>> urlClasses = new HashMap<>();
        Map<String, Object> controllerInstances = new HashMap<>();

        for (Class<?> clazz : controllers) {
            try {
                Object instance = clazz.getDeclaredConstructor().newInstance();
                registerControllerMethods(clazz, instance, urlMappings, urlClasses, controllerInstances);
            } catch (Exception e) {
                System.err.println("Erreur création instance: " + clazz.getName());
            }
        }

        storeInContext(urlMappings, urlClasses, controllerInstances);
        System.out.println("Initialisation terminée: " + urlMappings.size() + " URLs");
    }

    private void registerControllerMethods(Class<?> clazz, Object instance,
            Map<String, List<HttpMethodMapping>> urlMappings, Map<String, Class<?>> urlClasses,
            Map<String, Object> controllerInstances) {
        
        for (Method method : clazz.getDeclaredMethods()) {
            String url = "";
            String httpMethod = "ANY";
            
            // Détecter le type HTTP
            if (method.isAnnotationPresent(com.myframework.annotation.Get.class)) {
                com.myframework.annotation.Get annotation = method.getAnnotation(com.myframework.annotation.Get.class);
                url = normalizePath(annotation.value());
                httpMethod = "GET";
                System.out.println("GET détecté: " + url + " -> " + method.getName());
            } 
            else if (method.isAnnotationPresent(com.myframework.annotation.Post.class)) {
                com.myframework.annotation.Post annotation = method.getAnnotation(com.myframework.annotation.Post.class);
                url = normalizePath(annotation.value());
                httpMethod = "POST";
                System.out.println("POST détecté: " + url + " -> " + method.getName());
            }
            else if (method.isAnnotationPresent(com.myframework.annotation.Url.class)) {
                com.myframework.annotation.Url annotation = method.getAnnotation(com.myframework.annotation.Url.class);
                url = normalizePath(annotation.value());
                httpMethod = "ANY";
                System.out.println("URL détecté: " + url + " -> " + method.getName());
            }
            
            if (!url.isEmpty()) {
                url = url.toLowerCase();
                
                // Créer ou récupérer la liste des mappings pour cette URL
                List<HttpMethodMapping> mappings = urlMappings.get(url);
                if (mappings == null) {
                    mappings = new ArrayList<>();
                    urlMappings.put(url, mappings);
                    urlClasses.put(url, clazz);
                    controllerInstances.put(url, instance);
                }
                
                // Ajouter le nouveau mapping
                mappings.add(new HttpMethodMapping(method, httpMethod));
                
                System.out.println("Mapping " + httpMethod + ": " + url + " -> " + 
                                 clazz.getSimpleName() + "." + method.getName());
            }
        }
    }

    private void storeInContext(Map<String, List<HttpMethodMapping>> urlMappings, 
                                Map<String, Class<?>> urlClasses,
                                Map<String, Object> controllerInstances) {
        getServletContext().setAttribute("urlMappings", urlMappings);
        getServletContext().setAttribute("urlClasses", urlClasses);
        getServletContext().setAttribute("controllerInstances", controllerInstances);
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");

        String requestMethod = request.getMethod();
        System.out.println("=== NOUVELLE REQUÊTE ===");
        System.out.println("Méthode HTTP: " + requestMethod);
        
        String path = extractRequestPath(request);
        String cleanPath = normalizePath(path);
        System.out.println("URL demandée: " + cleanPath);

        ControllerMatch match = findControllerMatch(cleanPath);
        
        if (match.matchedUrl != null) {
            // Trouver la méthode qui correspond au verbe HTTP
            List<HttpMethodMapping> mappings = getUrlMappings().get(match.matchedUrl);
            HttpMethodMapping selectedMapping = null;
            
            if (mappings != null) {
                // Chercher d'abord une correspondance exacte
                for (HttpMethodMapping mapping : mappings) {
                    if (checkHttpMethod(mapping.httpMethod, requestMethod)) {
                        selectedMapping = mapping;
                        break;
                    }
                }
                
                // Si pas trouvé, chercher "ANY"
                if (selectedMapping == null) {
                    for (HttpMethodMapping mapping : mappings) {
                        if ("ANY".equals(mapping.httpMethod)) {
                            selectedMapping = mapping;
                            break;
                        }
                    }
                }
            }
            
            if (selectedMapping == null) {
                // Méthode HTTP non autorisée
                String allowedMethods = getAllowedMethods(mappings);
                System.out.println("ERREUR: Méthode " + requestMethod + " non autorisée");
                sendMethodNotAllowed(response, allowedMethods, requestMethod, match.matchedUrl);
                return;
            }
            
            // Mettre le mapping sélectionné dans l'objet match
            match.mapping = selectedMapping;
            handleControllerRequest(match, request, response);
        } else {
            handleStaticFiles(cleanPath, request, response);
        }
    }

    // Classe interne modifiée pour inclure le mapping
    private static class ControllerMatch {
        String matchedUrl;
        String extractedId;
        Map<String, String> urlParams;
        HttpMethodMapping mapping;  // Ajouté pour stocker la méthode sélectionnée
        
        ControllerMatch(String matchedUrl, String extractedId, Map<String, String> urlParams) {
            this.matchedUrl = matchedUrl;
            this.extractedId = extractedId;
            this.urlParams = urlParams != null ? urlParams : new HashMap<>();
        }
    }

    private ControllerMatch findControllerMatch(String requestedPath) {
        Map<String, List<HttpMethodMapping>> urlMappings = getUrlMappings();
        if (urlMappings == null) {
            return new ControllerMatch(null, null, null);
        }

        // 1. Chercher correspondance exacte
        if (urlMappings.containsKey(requestedPath)) {
            return new ControllerMatch(requestedPath, null, null);
        }

        Map<String, String> urlParams = new HashMap<>();
        String matchedUrl = findUrlWithBraces(requestedPath, urlMappings.keySet(), urlParams);
        if (matchedUrl != null) {
            return new ControllerMatch(matchedUrl, null, urlParams);
        }

        // 2. Chercher pattern avec ID (format: /motif/id)
        matchedUrl = findUrlWithId(requestedPath, urlMappings.keySet());
        if (matchedUrl != null) {
            String extractedId = extractIdFromUrl(requestedPath, matchedUrl);
            return new ControllerMatch(matchedUrl, extractedId, null);
        }

        return new ControllerMatch(null, null, null);
    }

    private String findUrlWithId(String requestedPath, Set<String> availableUrls) {
        for (String pattern : availableUrls) {
            if (isUrlWithIdPattern(requestedPath, pattern)) {
                System.out.println("Pattern avec ID trouvé: " + pattern);
                return pattern;
            }
        }
        return null;
    }

    private boolean isUrlWithIdPattern(String requestedPath, String pattern) {
        // Vérifier si requestedPath commence par pattern + / + quelque chose
        if (requestedPath.startsWith(pattern + "/")) {
            String remaining = requestedPath.substring(pattern.length() + 1);
            // Vérifier qu'il n'y a pas d'autre slash (un seul niveau)
            return !remaining.contains("/");
        }
        return false;
    }

    private String extractIdFromUrl(String requestedPath, String matchedUrl) {
        if (requestedPath.startsWith(matchedUrl + "/")) {
            return requestedPath.substring(matchedUrl.length() + 1);
        }
        return null;
    }

    private void handleControllerRequest(ControllerMatch match, HttpServletRequest request,
        HttpServletResponse response) throws ServletException, IOException {

    // 1️⃣ Récupérer ou créer le SessionId
    String sessionId = getSessionIdFromCookie(request);

    // 2️⃣ Sauvegarder le cookie immédiatement pour le navigateur
    saveSessionToCookie(sessionId, response);

    // 3️⃣ Récupérer ou créer la Map de session
    Map<String, Object> sessionMap = SessionManager.getInstance().getOrCreateSession(sessionId);

    // 4️⃣ Passer sessionMap aux paramètres du controller
    try {
        Method method = match.mapping.method;
        Object controllerInstance = getControllerInstances().get(match.matchedUrl);

        Object[] parameters = prepareMethodParameters(method, request, match.extractedId,
                                                      match.urlParams, sessionMap); // <-- inject sessionMap

        Object result = method.invoke(controllerInstance, parameters);

        if (result instanceof ModelView) {
            ModelView mv = (ModelView) result;
            populateModelViewFromRequest(request, mv);
        }

        handleControllerResult(match, method, result, parameters, request, response);

    } catch (Exception e) {
        throw new ServletException("Erreur exécution contrôleur", e);
    }
}


    

    private Object[] prepareMethodParameters(Method method, HttpServletRequest request, String extractedId,
            Map<String, String> urlParams, Map<String, Object> sessionMap) {
        Class<?>[] paramTypes = method.getParameterTypes();
        java.lang.reflect.Parameter[] params = method.getParameters();
        Object[] arguments = new Object[paramTypes.length];

        for (int i = 0; i < paramTypes.length; i++) {
            arguments[i] = getParameterValue(params[i], paramTypes[i], request, extractedId, i, urlParams, sessionMap);
        }

        return arguments;
    }

    private Object getParameterValue(java.lang.reflect.Parameter param, Class<?> paramType,
            HttpServletRequest request, String extractedId, int paramIndex, Map<String, String> urlParams, Map<String, Object> sessionMap) {
        
        System.out.println("=== DEBUG getParameterValue ===");
        System.out.println("  Paramètre: " + param.getName() + " (" + paramType.getSimpleName() + ")");
        System.out.println("  extractedId: " + extractedId);
        System.out.println("  urlParams: " + urlParams);
        System.out.println("  paramIndex: " + paramIndex);

        // 0. Vérifier annotation @Session (priorité très haute)
        if (param.isAnnotationPresent(Session.class)) {
           
            return sessionMap;
        }

        // 1. Vérifier annotation @Param (priorité haute)
        if (param.isAnnotationPresent(com.myframework.annotation.Param.class)) {
            String paramName = param.getAnnotation(com.myframework.annotation.Param.class).value();
            String value = request.getParameter(paramName);
            return convertParameter(value, paramType);
        }

        if (!isSimpleType(paramType)) {
        System.out.println("  → Détection objet " + paramType.getSimpleName());
        try {
            // Récupérer tous les paramètres
            Map<String, String[]> allParams = request.getParameterMap();
            System.out.println("  → Paramètres disponibles: " + allParams.keySet());
            
            // Créer l'objet récursivement
            Object obj = createObjectFromRequest(paramType, allParams, "");
            System.out.println("  → Objet créé: " + obj);
            return obj;
        } catch (Exception e) {
            System.err.println("  → Erreur création objet: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
        
        if (urlParams != null && !urlParams.isEmpty()) {
            // Convertir les valeurs en liste pour accéder par position
            List<String> paramValues = new ArrayList<>(urlParams.values());
            
            // Vérifier si on a assez de paramètres pour cette position
            if (paramIndex < paramValues.size()) {
                String value = paramValues.get(paramIndex);
                System.out.println("  Injection par position " + paramIndex + ": " + value);
                Object converted = convertParameter(value, paramType);
                System.out.println("  Converti en: " + converted + " (" + 
                                 (converted != null ? converted.getClass().getSimpleName() : "null") + ")");
                return converted;
            }
        }
        
        
        
        // 2. Vérifier si c'est le premier paramètre et qu'on a un ID extrait
        if (paramIndex == 0 && extractedId != null) {
            System.out.println("ID injecté dans paramètre " + param.getName() + ": " + extractedId);
            return convertParameter(extractedId, paramType);
        }
        
        // 3. HttpServletRequest
        if (paramType.equals(HttpServletRequest.class)) {
            return request;
        }

         if (isFileParameter(param, paramType)) {
        System.out.println("  → Appel FileUploadHandler.handleFileParameter()");
        return FileUploadHandler.handleFileParameter(param, paramType, request);
         }   
        
        // 4. Par défaut
        return null;
    }

    private Object convertParameter(String value, Class<?> targetType) {
        if (value == null) return null;

        try {
            if (targetType.equals(String.class)) return value;
            if (targetType.equals(Integer.class) || targetType.equals(int.class)) return Integer.parseInt(value);
            if (targetType.equals(Long.class) || targetType.equals(long.class)) return Long.parseLong(value);
            if (targetType.equals(Double.class) || targetType.equals(double.class)) return Double.parseDouble(value);
            if (targetType.equals(Boolean.class) || targetType.equals(boolean.class)) return Boolean.parseBoolean(value);
        } catch (NumberFormatException e) {
            return null;
        }

        return value;
    }

    private void handleControllerResult(ControllerMatch match, Method method, Object result,
            Object[] parameters, HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        
        if (result instanceof ModelView) {
            handleModelViewResult((ModelView) result, match.extractedId, request, response);
        } 
        boolean isJson = method.isAnnotationPresent(Json.class);

        if(isJson) {
        System.out.println("  → @Json détecté → JSON");
        handleJsonResponse(result, response);
        return;
        }
        
        if (result instanceof String) {
            displayResult(match, method, (String) result, parameters, request, response);
        } else {
            displaySimpleResult(result, response);
        }
    }

    private void handleModelViewResult(ModelView modelView, String extractedId, 
            HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        // Ajouter l'ID aux données ModelView si présent
        if (extractedId != null) {
            modelView.addObject("id", extractedId);
        }

        String viewName = modelView.getView();
        if (!viewName.endsWith(".jsp")) {
            viewName += ".jsp";
        }

         Map<String, Object> viewData = modelView.getData();
    
    // Boucler sur toutes les entrées de la Map
    for (Map.Entry<String, Object> entry : viewData.entrySet()) {
        String paramName = entry.getKey();
        Object paramValue = entry.getValue();
        
        // Ajouter comme attribut de requête pour qu'il soit accessible dans la JSP
        request.setAttribute(paramName, paramValue);
        
        // SPRINT 8: Ajouter aussi comme paramètre de requête si c'est une String
        // (pour compatibilité avec request.getParameter())
        if (paramValue != null) {
            request.setAttribute(paramName, paramValue);
            System.out.println("SPRINT 8 - Donnée ModelView injectée: " + paramName + " = " + paramValue);
        }
    }

       
        String viewPath = "/WEB-INF/views/" + viewName;
        System.out.println("Forward vers: " + viewPath);
        request.getRequestDispatcher(viewPath).forward(request, response);
    }

    private void displayResult(ControllerMatch match, Method method, String result,
            Object[] parameters, HttpServletRequest request, HttpServletResponse response) 
            throws IOException {
        
        boolean hasParameters = hasParameters(method, request) || match.extractedId != null;
        PrintWriter out = response.getWriter();

        out.println("<!DOCTYPE html>");
        out.println("<html><head><meta charset=\"UTF-8\"><title>Résultat</title></head><body>");

        // En-tête
        out.println("<h1>" + (hasParameters ? "Exécution avec paramètres" : "Mapping URL") + "</h1>");
        out.println("<h2>URL: " + match.matchedUrl + (match.extractedId != null ? "/" + match.extractedId : "") + "</h2>");

        // Afficher l'ID extrait s'il existe
        if (match.extractedId != null) {
            out.println("<h3>ID extrait de l'URL: " + match.extractedId + "</h3>");
        }

        // Section paramètres
        if (hasParameters) {
            displayParametersSection(method, parameters, request, match.extractedId, out);
        }

        // Informations contrôleur
        displayControllerInfo(method, out);

        // Résultat
        out.println("<h3>Résultat:</h3>");
        out.println("<div style='border:1px solid #ccc; padding:10px; background:#f9f9f9;'>");
        out.println("<p>" + result + "</p>");
        out.println("</div>");

        // URLs disponibles (seulement si pas de paramètres)
        if (!hasParameters) {
            displayAllMappedUrls(out);
        }

        out.println("</body></html>");
    }

    private boolean hasParameters(Method method, HttpServletRequest request) {
        return method.getParameterCount() > 0 || request.getParameterNames().hasMoreElements();
    }

    private void displayParametersSection(Method method, Object[] parameters,
            HttpServletRequest request, String extractedId, PrintWriter out) {
        
        out.println("<h3>Paramètres:</h3>");
        out.println("<table border='1' style='border-collapse: collapse;'>");
        out.println("<tr><th style='padding: 8px;'>Nom</th><th style='padding: 8px;'>Valeur</th><th style='padding: 8px;'>Source</th></tr>");

        java.lang.reflect.Parameter[] methodParams = method.getParameters();
        
        // Afficher l'ID extrait s'il existe
        if (extractedId != null && methodParams.length > 0) {
            String paramName = methodParams[0].getName();
            out.println("<tr>");
            out.println("<td style='padding: 8px;'>" + paramName + "</td>");
            out.println("<td style='padding: 8px;'><strong>" + extractedId + "</strong></td>");
            out.println("<td style='padding: 8px;'>URL</td>");
            out.println("</tr>");
        }

        // Afficher les autres paramètres
        for (int i = 0; i < methodParams.length; i++) {
            // Sauter le premier paramètre si c'est l'ID extrait
            if (i == 0 && extractedId != null) continue;
            
            String paramValue = parameters[i] != null ? parameters[i].toString() : "null";
            String source = getParameterSource(methodParams[i]);

            out.println("<tr>");
            out.println("<td style='padding: 8px;'>" + methodParams[i].getName() + "</td>");
            out.println("<td style='padding: 8px;'>" + paramValue + "</td>");
            out.println("<td style='padding: 8px;'>" + source + "</td>");
            out.println("</tr>");
        }

        // Paramètres de requête HTTP
        Enumeration<String> reqParams = request.getParameterNames();
        while (reqParams.hasMoreElements()) {
            String paramName = reqParams.nextElement();
            String paramValue = request.getParameter(paramName);
            out.println("<tr>");
            out.println("<td style='padding: 8px;'>" + paramName + "</td>");
            out.println("<td style='padding: 8px;'>" + paramValue + "</td>");
            out.println("<td style='padding: 8px;'>Requête HTTP</td>");
            out.println("</tr>");
        }

        out.println("</table>");
    }

    private String getParameterSource(java.lang.reflect.Parameter param) {
        if (param.isAnnotationPresent(com.myframework.annotation.Param.class)) {
            return "Query: " + param.getAnnotation(com.myframework.annotation.Param.class).value();
        }
        if (param.getType().equals(HttpServletRequest.class)) {
            return "HttpServletRequest";
        }
        return "Direct";
    }

    private void displayControllerInfo(Method method, PrintWriter out) {
        out.println("<h3>Informations contrôleur:</h3>");
        out.println("<ul>");
        out.println("<li>Classe: " + method.getDeclaringClass().getSimpleName() + "</li>");
        out.println("<li>Méthode: " + method.getName() + "()</li>");
        out.println("<li>Type retour: " + method.getReturnType().getSimpleName() + "</li>");

        Class<?>[] params = method.getParameterTypes();
        if (params.length > 0) {
            out.print("<li>Paramètres méthode: ");
            for (int i = 0; i < params.length; i++) {
                out.print(params[i].getSimpleName());
                if (i < params.length - 1) out.print(", ");
            }
            out.println("</li>");
        }
        out.println("</ul>");
    }

    private void displayAllMappedUrls(PrintWriter out) {
        Map<String, List<HttpMethodMapping>> allMappings = getUrlMappings();
        if (allMappings != null && !allMappings.isEmpty()) {
            out.println("<h3>Toutes les URLs mappées:</h3>");
            out.println("<ul>");
            for (Map.Entry<String, List<HttpMethodMapping>> entry : allMappings.entrySet()) {
                String url = entry.getKey();
                List<HttpMethodMapping> mappings = entry.getValue();
                
                out.print("<li>" + url + " [");
                for (int i = 0; i < mappings.size(); i++) {
                    out.print(mappings.get(i).httpMethod);
                    if (i < mappings.size() - 1) {
                        out.print(", ");
                    }
                }
                out.println("]</li>");
            }
            out.println("</ul>");
        }
    }

    private void displaySimpleResult(Object result, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        out.println("<html><body>");
        out.println("<h1>Résultat contrôleur</h1>");
        out.println("<p>Type: " + result.getClass().getSimpleName() + "</p>");
        out.println("<p>Valeur: " + result + "</p>");
        out.println("</body></html>");
    }

    // ========== MÉTHODES UTILITAIRES ==========

    private String extractRequestPath(HttpServletRequest request) {
        String path = request.getPathInfo();
        if (path == null) {
            path = request.getServletPath();
        }
        return (path == null || path.equals("/") || path.isEmpty()) ? "/index" : path;
    }

    private String normalizePath(String path) {
        if (path == null || path.isEmpty()) return "/";
        
        int queryIndex = path.indexOf('?');
        if (queryIndex > -1) {
            path = path.substring(0, queryIndex);
        }

        String clean = path.startsWith("/") ? path : "/" + path;
        if (clean.endsWith("/") && clean.length() > 1) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean;
    }
    
    @SuppressWarnings("unchecked")
    private Map<String, List<HttpMethodMapping>> getUrlMappings() {
        return (Map<String, List<HttpMethodMapping>>) getServletContext().getAttribute("urlMappings");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getControllerInstances() {
        return (Map<String, Object>) getServletContext().getAttribute("controllerInstances");
    }

    // ========== GESTION FICHIERS STATIQUES ==========

    private void handleStaticFiles(String cleanPath, HttpServletRequest request,
            HttpServletResponse response) throws IOException, ServletException {
        String filePath = cleanPath.startsWith("/") ? cleanPath.substring(1) : cleanPath;
        System.out.println("Recherche fichier: " + filePath);

        if (filePath.toLowerCase().startsWith("web-inf")) {
            response.sendError(404);
            return;
        }

        if (filePath.endsWith(".jsp")) {
            request.getRequestDispatcher("/" + filePath).forward(request, response);
            return;
        }

        if (serveFromResources(filePath, response) || serveFromWebapp(filePath, request, response)) {
            return;
        }

        serveDynamicContent(filePath, response);
    }

    private boolean serveFromResources(String cleanPath, HttpServletResponse response) throws IOException {
        String resourcePath = "/pages/" + (cleanPath.endsWith(".html") ? cleanPath : cleanPath + ".html");
        InputStream stream = getClass().getClassLoader().getResourceAsStream(resourcePath);

        if (stream != null) {
            copyStreamToResponse(stream, response);
            return true;
        }
        return false;
    }

    private boolean serveFromWebapp(String cleanPath, HttpServletRequest request,
            HttpServletResponse response) throws ServletException, IOException {
        String webappPath = "/" + (cleanPath.endsWith(".html") ? cleanPath : cleanPath + ".html");
        RequestDispatcher dispatcher = request.getRequestDispatcher(webappPath);

        if (dispatcher != null) {
            dispatcher.forward(request, response);
            return true;
        }
        return false;
    }

    private void copyStreamToResponse(InputStream stream, HttpServletResponse response) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream));
        PrintWriter out = response.getWriter();
        String line;
        while ((line = reader.readLine()) != null) {
            out.println(line);
        }
        reader.close();
        stream.close();
    }

    private void serveDynamicContent(String cleanPath, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html><head><meta charset=\"UTF-8\"><title>Page non trouvée</title></head>");
        out.println("<body>");
        out.println("<h1>Page: " + cleanPath + "</h1>");
        out.println("<p>Fichier " + cleanPath + ".html non trouvé</p>");
        out.println("</body></html>");
    }

    private String findUrlWithBraces(String requestedPath, Set<String> availableUrls, 
                                Map<String, String> urlParams) {
        for (String pattern : availableUrls) {
            if (pattern.contains("{") && pattern.contains("}")) {
                if (matchBracesPattern(requestedPath, pattern, urlParams)) {
                    System.out.println("Pattern avec {} trouvé: " + pattern);
                    return pattern;
                }
            }
        }
        return null;
    }

    private boolean matchBracesPattern(String requestedPath, String pattern, 
                                      Map<String, String> params) {
        if (requestedPath.contains("{") || requestedPath.contains("}")) {
            return false;
        }

        String regex = pattern;
        regex = regex.replace(".", "\\.");
        regex = regex.replaceAll("\\{[^}]+\\}", "([^/]+)");
        regex = "^" + regex + "$";
        
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(regex);
        java.util.regex.Matcher m = p.matcher(requestedPath);
        
        if (m.matches()) {
            List<String> paramNames = extractParamNamesFromPattern(pattern);
            
            for (int i = 0; i < paramNames.size(); i++) {
                String paramName = paramNames.get(i);
                String paramValue = m.group(i + 1);
                params.put(paramName, paramValue);
                System.out.println("   - " + paramName + " = " + paramValue);
            }
            
            return true;
        }
        
        return false;
    }

    private List<String> extractParamNamesFromPattern(String pattern) {
        List<String> paramNames = new ArrayList<>();
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("\\{([^}]+)\\}");
        java.util.regex.Matcher m = p.matcher(pattern);
        
        while (m.find()) {
            paramNames.add(m.group(1));
        }
        
        return paramNames;
    }
    
    private boolean checkHttpMethod(String allowedMethod, String requestMethod) {
        if ("ANY".equals(allowedMethod)) return true;
        return allowedMethod.equalsIgnoreCase(requestMethod);
    }

    private String getAllowedMethods(List<HttpMethodMapping> mappings) {
        if (mappings == null || mappings.isEmpty()) {
            return "Aucune";
        }
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mappings.size(); i++) {
            HttpMethodMapping mapping = mappings.get(i);
            sb.append(mapping.httpMethod);
            if (i < mappings.size() - 1) {
                sb.append(", ");
            }
        }
        return sb.toString();
    }

    private void sendMethodNotAllowed(HttpServletResponse response, 
                                     String allowedMethods, String requestMethod,
                                     String url) throws IOException {
        response.setStatus(405);
        response.setContentType("text/html;charset=UTF-8");
        
        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html><head><meta charset=\"UTF-8\"><title>405 Method Not Allowed</title></head>");
        out.println("<body>");
        out.println("<h1>405 - Méthode non autorisée</h1>");
        out.println("<p>URL: " + url + "</p>");
        out.println("<p>Méthode utilisée: <strong>" + requestMethod + "</strong></p>");
        out.println("<p>Méthode(s) autorisée(s): <strong>" + allowedMethods + "</strong></p>");
        
        if ("GET".equals(requestMethod) && allowedMethods.contains("POST")) {
            out.println("<h3>Solution :</h3>");
            out.println("<p>Cette URL nécessite un formulaire avec method=\"post\"</p>");
            out.println("<pre>&lt;form action=\"" + url + "\" method=\"post\"&gt;");
            out.println("  &lt;!-- champs du formulaire --&gt;");
            out.println("  &lt;button type=\"submit\"&gt;Envoyer&lt;/button&gt;");
            out.println("&lt;/form&gt;</pre>");
        } else if ("POST".equals(requestMethod) && allowedMethods.contains("GET")) {
            out.println("<h3>Solution :</h3>");
            out.println("<p>Utilisez un lien simple : <a href=\"" + url + "\">" + url + "</a></p>");
        }
        
        out.println("</body></html>");
    }
    
    private static class HttpMethodMapping {
        Method method;
        String httpMethod;
        
        HttpMethodMapping(Method method, String httpMethod) {
            this.method = method;
            this.httpMethod = httpMethod;
        }
    }

    /**
 * SPRINT 8: Récupère tous les paramètres de la requête et les ajoute au ModelView
 */
private void populateModelViewFromRequest(HttpServletRequest request, ModelView modelView) {
    Enumeration<String> parameterNames = request.getParameterNames();
    
    while (parameterNames.hasMoreElements()) {
        String paramName = parameterNames.nextElement();
        String[] paramValues = request.getParameterValues(paramName);
        
        if (paramValues != null && paramValues.length > 0) {
            if (paramValues.length == 1) {
                // Un seul valeur = String simple
                modelView.addObject(paramName, paramValues[0]);
                System.out.println("SPRINT 8 - Paramètre ajouté: " + paramName + " = " + paramValues[0]);
            } else {
                // Plusieurs valeurs = tableau
                modelView.addObject(paramName, paramValues);
                System.out.println("SPRINT 8 - Paramètre tableau ajouté: " + paramName + " = " + Arrays.toString(paramValues));
            }
        }
    }
    
    // Ajouter aussi les attributs de requête
    Enumeration<String> attributeNames = request.getAttributeNames();
    while (attributeNames.hasMoreElements()) {
        String attrName = attributeNames.nextElement();
        Object attrValue = request.getAttribute(attrName);
        if (!modelView.getData().containsKey(attrName)) {
            modelView.addObject(attrName, attrValue);
        }
    }
}
private boolean isSimpleType(Class<?> type) {
    // Types Java standards (packages java.lang, java.util, etc.)
    if (type.getName().startsWith("java.")) {
        return true;
    }
    
    // Types primitifs
    if (type.isPrimitive()) {
        return true;
    }
    
    // HttpServletRequest
    if (type.equals(HttpServletRequest.class)) {
        return true;
    }
    
    // Pour nous, tout le reste est un "objet complexe" qu'on peut instancier
    return false;
}
/**
 * SPRINT 8 BIS : Crée un objet à partir des paramètres de la requête
 */

private Object createObjectFromRequest(Class<?> clazz, Map<String, String[]> allParams, String prefix) 
        throws Exception {
    
    System.out.println("    → createObjectFromRequest: " + clazz.getSimpleName() + 
                      " (prefix='" + prefix + "')");
    
    // 1. Créer l'instance
    Object instance = clazz.getDeclaredConstructor().newInstance();
    
    // 2. Séparer les paramètres directs et imbriqués
    Map<String, String[]> directParams = new HashMap<>();
    Map<String, Map<String, String[]>> nestedParams = new HashMap<>();
    
    for (Map.Entry<String, String[]> entry : allParams.entrySet()) {
        String paramName = entry.getKey();
        
        // Vérifier si ce paramètre appartient à cet objet
        if (prefix.length() > 0 && !paramName.startsWith(prefix)) {
            continue; // Ce paramètre n'est pas pour cet objet
        }
        
        // Enlever le préfixe
        String cleanName = prefix.length() > 0 ? 
            paramName.substring(prefix.length()) : paramName;
        
        // Vérifier si c'est un paramètre imbriqué (contient un point)
        if (cleanName.contains(".")) {
            // Ex: "adresse.rue" → fieldName="adresse", nestedField="rue"
            String[] parts = cleanName.split("\\.", 2);
            String fieldName = parts[0];
            String nestedField = parts[1];
            
            if (!nestedParams.containsKey(fieldName)) {
                nestedParams.put(fieldName, new HashMap<>());
            }
            // Stocker avec le nom complet pour la récursion
            nestedParams.get(fieldName).put(prefix + fieldName + "." + nestedField, entry.getValue());
        } else {
            // Paramètre direct
            directParams.put(cleanName, entry.getValue());
        }
    }
    
    System.out.println("      Direct: " + directParams.keySet());
    System.out.println("      Nested: " + nestedParams.keySet());
    
    // 3. Traiter les champs directs (simples)
    for (Field field : clazz.getDeclaredFields()) {
        field.setAccessible(true);
        String fieldName = field.getName();
        
        if (directParams.containsKey(fieldName)) {
            String[] values = directParams.get(fieldName);
            if (values != null && values.length > 0) {
                setFieldValue(field, instance, values[0]);
                System.out.println("      " + fieldName + " = '" + values[0] + "'");
            }
        }
    }
    
    // 4. Traiter les objets imbriqués
    for (Field field : clazz.getDeclaredFields()) {
        field.setAccessible(true);
        String fieldName = field.getName();
        Class<?> fieldType = field.getType();
        
        if (nestedParams.containsKey(fieldName)) {
            System.out.println("      → Traitement champ imbriqué: " + fieldName);
            
            // Vérifier si c'est un type simple (on ne peut pas imbriquer des String, int, etc.)
            if (!isSimpleType(fieldType)) {
                // Créer l'objet imbriqué récursivement
                Map<String, String[]> subParams = nestedParams.get(fieldName);
                Object nestedObject = createObjectFromRequest(fieldType, subParams, prefix + fieldName + ".");
                
                // Attacher à l'objet parent
                field.set(instance, nestedObject);
                System.out.println("        ✅ " + fieldName + " = " + nestedObject);
            } else {
                System.err.println("        ⚠️  " + fieldName + " est un type simple, pas d'imbrication possible");
            }
        }
    }
    
    return instance;
}

/**
 * SPRINT 8 BIS : Définit la valeur d'un champ avec conversion de type
 */
private void setFieldValue(Field field, Object instance, String value) 
        throws IllegalAccessException {
    
    if (value == null || value.trim().isEmpty()) {
        return;
    }
    
    Class<?> type = field.getType();
    
    try {
        if (type.equals(String.class)) {
            field.set(instance, value);
        } else if (type.equals(Integer.class) || type.equals(int.class)) {
            field.set(instance, Integer.parseInt(value));
        } else if (type.equals(Long.class) || type.equals(long.class)) {
            field.set(instance, Long.parseLong(value));
        } else if (type.equals(Double.class) || type.equals(double.class)) {
            field.set(instance, Double.parseDouble(value));
        } else if (type.equals(Float.class) || type.equals(float.class)) {
            field.set(instance, Float.parseFloat(value));
        } else if (type.equals(Boolean.class) || type.equals(boolean.class)) {
            // Accepter plusieurs formats
            String lower = value.toLowerCase();
            boolean boolValue = lower.equals("true") || lower.equals("on") || 
                               lower.equals("1") || lower.equals("yes");
            field.set(instance, boolValue);
        } else if (type.isEnum()) {
            // Pour les enums
            @SuppressWarnings({ "unchecked", "rawtypes" })
            Enum<?> enumValue = Enum.valueOf((Class<Enum>) type, value.toUpperCase());
            field.set(instance, enumValue);
        } else {
            // Type non géré - on ne peut pas l'instancier à partir d'une String
            System.err.println("Type non géré: " + type.getName());
        }
    } catch (Exception e) {
        System.err.println("Erreur conversion " + field.getName() + " (" + 
                         type.getSimpleName() + "): '" + value + "'");
    }
}
private void handleJsonResponse(Object result, HttpServletResponse response) 
        throws IOException {
    
    response.setContentType("application/json");
    response.setCharacterEncoding("UTF-8");
    
    PrintWriter out = response.getWriter();
    
    if (result == null) {
        out.write("null");
        return;
    }
    
    // Utilisation de JsonUtil
    String json = JsonUtil.toJson(result);
    out.write(json);
    
    System.out.println("JSON généré: " + 
        (json.length() > 100 ? json.substring(0, 100) + "..." : json));
}
private boolean isFileParameter(java.lang.reflect.Parameter param, Class<?> paramType) {

    if (param.isAnnotationPresent(com.myframework.annotation.FileParam.class)) {
        return true;
    }

    System.out.println("  Vérification fichier pour paramètre: " + param.getName() + 
                      ", type: " + paramType.getSimpleName());
    
    if (Map.class.isAssignableFrom(paramType)) {
        System.out.println("  → C'est une Map, vérification génériques...");
        
       
        String paramName = param.getName().toLowerCase();
        System.out.println("  → Nom paramètre: " + paramName);
   
        boolean isFileMap = paramName.contains("file") || 
                           paramName.contains("fichier") || 
                           paramName.contains("upload") || 
                           paramName.contains("doc") ||
                           paramName.contains("photo") ||
                           paramName.contains("image");
        
        System.out.println("  → Est fichier? " + isFileMap);
        return isFileMap;
    }
    
    
    if (paramType.equals(byte[].class) || paramType.equals(byte[][].class)) {
        System.out.println("  → Type byte[] détecté");
        return true;
    }
    
    return false;
}
private boolean isMultipartRequest(HttpServletRequest request) {
    String contentType = request.getContentType();
    return contentType != null && 
           contentType.toLowerCase().startsWith("multipart/form-data");
}

/**
 * Récupère l'ID de session depuis le cookie de la requête
 * Si pas de cookie de session, génère un nouvel ID
 */
private String getSessionIdFromCookie(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies != null) {
        for (Cookie cookie : cookies) {
            if (SESSION_COOKIE_NAME.equals(cookie.getName())) {
                String sessionId = cookie.getValue();
                System.out.println("✔ SessionId trouvé dans le cookie: " + sessionId);
                return sessionId;
            }
        }
    }
    
    // Pas de cookie de session - générer un nouvel ID
    String newSessionId = java.util.UUID.randomUUID().toString();
    System.out.println("✔ Nouveau SessionId généré: " + newSessionId);
    return newSessionId;
}

/**
 * Sauvegarde l'ID de session dans un cookie de la réponse
 */
private void saveSessionToCookie(String sessionId, HttpServletResponse response) {
    Cookie sessionCookie = new Cookie(SESSION_COOKIE_NAME, sessionId);
    
    // Configuration du cookie
    sessionCookie.setMaxAge(-1); // Cookie de session (supprimé à la fermeture du navigateur)
    sessionCookie.setHttpOnly(true); // Non accessible par JavaScript
    sessionCookie.setPath("/"); // Disponible pour tout le site
    
    response.addCookie(sessionCookie);
    System.out.println("✔ Cookie de session sauvegardé: " + sessionId);
}
}