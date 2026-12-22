package com.careeros.careeros_backend.service;
public interface AccountMailDelivery {
    boolean availableFor(String email);
    void send(String email,String purpose,String token);
}
