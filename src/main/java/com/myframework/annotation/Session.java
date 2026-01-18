package com.myframework.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.PARAMETER)  
@Retention(RetentionPolicy.RUNTIME)
public @interface Session {
    // Annotation pour injecter la map de session dans les méthodes controller
    // Permet de passer Map<String, Object> contenant les variables de session
}
