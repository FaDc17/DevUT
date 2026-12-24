
package com.devut.service;
 
import com.devut.model.Event;
 
/** Contrato para generar fichas: permite cambiar de proveedor de IA sin tocar el resto. */
public interface EditorialGenerator {
 
    record Ficha(String tipoEvento, String bloquesJson) {}
 
    boolean disponible();
 
    Ficha generar(Event event);
}
 