package tn.esprit.meteosentinel.service;

import java.util.UUID;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String resource, UUID id) {
        super(resource + " introuvable avec l'identifiant " + id);
    }
}
