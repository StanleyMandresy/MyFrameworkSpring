package com.myframework.util;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SessionManager {
    
    private static final SessionManager instance = new SessionManager();
    
    // Sessions: sessionId -> Map de variables de session
    private final Map<String, Map<String, Object>> sessions = new ConcurrentHashMap<>();
    
    // Durée de vie des sessions (en millisecondes) - 30 minutes par défaut
    private static final long SESSION_TIMEOUT = 30 * 60 * 1000;
    
    // Timestamps: sessionId -> dernier accès
    private final Map<String, Long> lastAccess = new ConcurrentHashMap<>();
    
    private SessionManager() {
        // Démarrer un thread de nettoyage des sessions expirées
        startSessionCleanupThread();
    }
    
    public static SessionManager getInstance() {
        return instance;
    }
    
    /**
     * Crée ou récupère une session par son ID
     */
    public Map<String, Object> getOrCreateSession(String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = generateSessionId();
        }
        
        String finalSessionId = sessionId;
        
        sessions.putIfAbsent(finalSessionId, new ConcurrentHashMap<>());
        updateLastAccess(finalSessionId);
        
        return sessions.get(finalSessionId);
    }
    
    /**
     * Récupère une session existante
     */
    public Map<String, Object> getSession(String sessionId) {
        if (sessionId != null && sessions.containsKey(sessionId)) {
            updateLastAccess(sessionId);
            return sessions.get(sessionId);
        }
        return new ConcurrentHashMap<>();
    }
    
    /**
     * Ajoute une variable à la session
     */
    public void setAttribute(String sessionId, String name, Object value) {
        if (sessionId != null) {
            Map<String, Object> session = getOrCreateSession(sessionId);
            session.put(name, value);
            updateLastAccess(sessionId);
        }
    }
    
    /**
     * Récupère une variable de la session
     */
    public Object getAttribute(String sessionId, String name) {
        if (sessionId != null) {
            Map<String, Object> session = getSession(sessionId);
            updateLastAccess(sessionId);
            return session.get(name);
        }
        return null;
    }
    
    /**
     * Supprime une variable de la session
     */
    public void removeAttribute(String sessionId, String name) {
        if (sessionId != null && sessions.containsKey(sessionId)) {
            sessions.get(sessionId).remove(name);
            updateLastAccess(sessionId);
        }
    }
    
    /**
     * Invalide (supprime) une session
     */
    public void invalidateSession(String sessionId) {
        sessions.remove(sessionId);
        lastAccess.remove(sessionId);
    }
    
    /**
     * Génère un ID de session unique
     */
    private String generateSessionId() {
        return UUID.randomUUID().toString();
    }
    
    /**
     * Met à jour l'heure du dernier accès à la session
     */
    private void updateLastAccess(String sessionId) {
        lastAccess.put(sessionId, System.currentTimeMillis());
    }
    
    /**
     * Démarre un thread de nettoyage des sessions expirées
     */
    private void startSessionCleanupThread() {
        Thread cleanupThread = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(60000); // Vérifier toutes les minutes
                    long currentTime = System.currentTimeMillis();
                    
                    // Supprimer les sessions expirées
                    lastAccess.entrySet().removeIf(entry -> 
                        (currentTime - entry.getValue()) > SESSION_TIMEOUT
                    );
                    
                    // Supprimer les sessions des maps
                    sessions.keySet().retainAll(lastAccess.keySet());
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        });
        
        cleanupThread.setDaemon(true);
        cleanupThread.setName("SessionCleanupThread");
        cleanupThread.start();
    }
    
    /**
     * Obtient la durée de vie des sessions
     */
    public static long getSessionTimeout() {
        return SESSION_TIMEOUT;
    }
}
