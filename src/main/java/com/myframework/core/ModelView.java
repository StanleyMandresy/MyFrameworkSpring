package com.myframework.core;

import java.util.HashMap;
import java.util.Map;

public class ModelView {
    private String view;  // Nom de la vue (ex: "hello.jsp")
    private Map<String, Object> data;  // Données à envoyer à la vue
    
    public ModelView(String view) {
        this.view = view;
        this.data = new HashMap<>();
    }
    
    public String getView() {
        return view;
    }
    
    public void setView(String view) {
        this.view = view;
    }
    
    public Map<String, Object> getData() {
        return data;
    }
    
    public void setData(Map<String, Object> data) {
        this.data = data;
    }
    
    // Méthodes utilitaires pour ajouter des données
    public void addObject(String key, Object value) {
        this.data.put(key, value);
    }
    
    public Object getObject(String key) {
        return this.data.get(key);
    }
    
    public void removeObject(String key) {
        this.data.remove(key);
    }
}