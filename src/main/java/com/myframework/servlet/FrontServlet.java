package com.myframework.servlet;

import java.io.*;
import java.lang.reflect.Method;
import java.util.ArrayList;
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
        initializeControllers();
    }

    private void initializeControllers() {
        ControllerScanner scanner = new ControllerScanner();
        List<Class<?>> controllers = scanner.scan();

        Map<String, Method> urlMappings = new HashMap<>();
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
            Map<String, Method> urlMappings, Map<String, Class<?>> urlClasses,
            Map<String, Object> controllerInstances) {
        for (Method method : clazz.getDeclaredMethods()) {
            if (method.isAnnotationPresent(com.myframework.annotation.Url.class)) {
                String url = normalizePath(method.getAnnotation(com.myframework.annotation.Url.class).value())
                        .toLowerCase();
                urlMappings.put(url, method);
                urlClasses.put(url, clazz);
                controllerInstances.put(url, instance);
                System.out.println("Mapping: " + url + " -> " + clazz.getSimpleName() + "." + method.getName());
            }
        }
    }

    private void storeInContext(Map<String, Method> urlMappings, Map<String, Class<?>> urlClasses,
            Map<String, Object> controllerInstances) {
        getServletContext().setAttribute("urlMappings", urlMappings);
        getServletContext().setAttribute("urlClasses", urlClasses);
        getServletContext().setAttribute("controllerInstances", controllerInstances);
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");

        String path = extractRequestPath(request);
        String cleanPath = normalizePath(path);
        System.out.println("URL demandee: " + cleanPath);

        Map<String, Method> urlMappings = getUrlMappings();
        if (urlMappings == null) {
            handleStaticFiles(cleanPath, request, response);
            return;
        }

        if (urlMappings.containsKey(cleanPath)) {
            handleControllerRequest(cleanPath, request, response);
        } else {
            handleStaticFiles(cleanPath, request, response);
        }
    }

    private String extractRequestPath(HttpServletRequest request) {
        String path = request.getPathInfo();
        if (path == null) {
            path = request.getServletPath();
        }
        if (path == null || path.equals("/") || path.isEmpty()) {
            return "/index";
        }
        return path;
    }

    private void handleControllerRequest(String url, HttpServletRequest request,
            HttpServletResponse response) throws ServletException, IOException {
        System.out.println("Controleur trouve: " + url);

        try {
            Method method = getUrlMappings().get(url);
            Object controllerInstance = getControllerInstances().get(url);
            Object[] parameters = prepareMethodParameters(method, request);
            Object result = method.invoke(controllerInstance, parameters);

            handleControllerResult(url, method, result, parameters, request, response);
        } catch (Exception e) {
            throw new ServletException("Erreur execution controleur", e);
        }
    }

    private void handleControllerResult(String url, Method method, Object result,
            Object[] parameters, HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        if (result instanceof ModelView) {
            forwardToView((ModelView) result, request, response);
        } else if (result instanceof String) {
            displayResult(url, method, (String) result, parameters, request, response);
        } else {
            displaySimpleResult(result, response);
        }
    }

    private void forwardToView(ModelView modelView, HttpServletRequest request,
            HttpServletResponse response) throws ServletException, IOException {
        String viewName = modelView.getView();
        if (!viewName.endsWith(".jsp")) {
            viewName += ".jsp";
        }

        for (Map.Entry<String, Object> entry : modelView.getData().entrySet()) {
            request.setAttribute(entry.getKey(), entry.getValue());
        }

        String viewPath = "/WEB-INF/views/" + viewName;
        System.out.println("Forward vers: " + viewPath);
        request.getRequestDispatcher(viewPath).forward(request, response);
    }

    private void displayResult(String url, Method method, String result,
            Object[] parameters, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        boolean hasParameters = hasParameters(method, request);

        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html><head><meta charset=\"UTF-8\"><title>Resultat</title></head><body>");

        out.println("<h1>" + (hasParameters ? "Execution avec parametres" : "Mapping URL") + "</h1>");
        out.println("<h2>URL: " + url + "</h2>");

        if (hasParameters) {
            displayParametersSection(method, parameters, request, out);
        }

        displayControllerInfo(method, out);
        displayResultSection(result, out);

        if (!hasParameters) {
            displayAllMappedUrls(out);
        }

        out.println("</body></html>");
    }

    private boolean hasParameters(Method method, HttpServletRequest request) {
        return method.getParameterCount() > 0 || request.getParameterNames().hasMoreElements();
    }

    private void displayParametersSection(Method method, Object[] parameters,
            HttpServletRequest request, PrintWriter out) {
        out.println("<h3>Parametres:</h3>");
        out.println("<table border='1'><tr><th>Nom</th><th>Valeur</th><th>Source</th></tr>");

        java.lang.reflect.Parameter[] methodParams = method.getParameters();
        for (int i = 0; i < methodParams.length; i++) {
            String paramValue = parameters[i] != null ? parameters[i].toString() : "null";
            String source = "Direct";

            if (methodParams[i].isAnnotationPresent(com.myframework.annotation.Param.class)) {
                com.myframework.annotation.Param ann = methodParams[i]
                        .getAnnotation(com.myframework.annotation.Param.class);
                source = "Query: " + ann.value();
            } else if (methodParams[i].getType().equals(HttpServletRequest.class)) {
                source = "HttpServletRequest";
            }

            out.println("<tr>");
            out.println("<td>" + methodParams[i].getName() + "</td>");
            out.println("<td>" + paramValue + "</td>");
            out.println("<td>" + source + "</td>");
            out.println("</tr>");
        }

        Enumeration<String> reqParams = request.getParameterNames();
        while (reqParams.hasMoreElements()) {
            String paramName = reqParams.nextElement();
            String paramValue = request.getParameter(paramName);
            out.println("<tr><td>" + paramName + "</td><td>" + paramValue + "</td><td>Requete HTTP</td></tr>");
        }

        out.println("</table>");
    }

    private void displayControllerInfo(Method method, PrintWriter out) {
        out.println("<h3>Informations controleur:</h3>");
        out.println("<ul>");
        out.println("<li>Classe: " + method.getDeclaringClass().getSimpleName() + "</li>");
        out.println("<li>Methode: " + method.getName() + "()</li>");
        out.println("<li>Type retour: " + method.getReturnType().getSimpleName() + "</li>");

        Class<?>[] params = method.getParameterTypes();
        if (params.length > 0) {
            out.print("<li>Parametres methode: ");
            for (int i = 0; i < params.length; i++) {
                out.print(params[i].getSimpleName());
                if (i < params.length - 1)
                    out.print(", ");
            }
            out.println("</li>");
        }
        out.println("</ul>");
    }

    private void displayResultSection(String result, PrintWriter out) {
        out.println("<h3>Resultat:</h3>");
        out.println("<div style='border:1px solid #ccc; padding:10px; background:#f9f9f9;'>");
        out.println("<p>" + result + "</p>");
        out.println("</div>");
    }

    private void displayAllMappedUrls(PrintWriter out) {
        Map<String, Method> allMappings = getUrlMappings();
        if (allMappings != null && !allMappings.isEmpty()) {
            out.println("<h3>Toutes les URLs mappees:</h3>");
            out.println("<ul>");
            for (String mappedUrl : allMappings.keySet()) {
                out.println("<li><a href=\"" + mappedUrl + "\">" + mappedUrl + "</a></li>");
            }
            out.println("</ul>");
        }
    }

    private void displaySimpleResult(Object result, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        out.println("<html><body>");
        out.println("<h1>Resultat controleur</h1>");
        out.println("<p>Type: " + result.getClass().getSimpleName() + "</p>");
        out.println("<p>Valeur: " + result + "</p>");
        out.println("</body></html>");
    }

    private Object[] prepareMethodParameters(Method method, HttpServletRequest request) {
        Class<?>[] paramTypes = method.getParameterTypes();
        java.lang.reflect.Parameter[] params = method.getParameters();
        Object[] arguments = new Object[paramTypes.length];

        for (int i = 0; i < paramTypes.length; i++) {
            arguments[i] = getParameterValue(params[i], paramTypes[i], request);
        }

        return arguments;
    }

    private Object getParameterValue(java.lang.reflect.Parameter param, Class<?> paramType,
            HttpServletRequest request) {
        if (param.isAnnotationPresent(com.myframework.annotation.Param.class)) {
            String paramName = param.getAnnotation(com.myframework.annotation.Param.class).value();
            String value = request.getParameter(paramName);
            return convertParameter(value, paramType);
        } else if (paramType.equals(HttpServletRequest.class)) {
            return request;
        }
        return null;
    }

    private Object convertParameter(String value, Class<?> targetType) {
        if (value == null)
            return null;

        try {
            if (targetType.equals(String.class))
                return value;
            if (targetType.equals(Integer.class) || targetType.equals(int.class))
                return Integer.parseInt(value);
            if (targetType.equals(Long.class) || targetType.equals(long.class))
                return Long.parseLong(value);
            if (targetType.equals(Double.class) || targetType.equals(double.class))
                return Double.parseDouble(value);
            if (targetType.equals(Boolean.class) || targetType.equals(boolean.class))
                return Boolean.parseBoolean(value);
        } catch (NumberFormatException e) {
            return null;
        }

        return value;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Method> getUrlMappings() {
        return (Map<String, Method>) getServletContext().getAttribute("urlMappings");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getControllerInstances() {
        return (Map<String, Object>) getServletContext().getAttribute("controllerInstances");
    }

    private String normalizePath(String path) {
        if (path == null || path.isEmpty())
            return "/";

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
        out.println("<html><head><meta charset=\"UTF-8\"><title>Page non trouvee</title></head>");
        out.println("<body>");
        out.println("<h1>Page: " + cleanPath + "</h1>");
        out.println("<p>Fichier " + cleanPath + ".html non trouve</p>");
        out.println("</body></html>");
    }
}