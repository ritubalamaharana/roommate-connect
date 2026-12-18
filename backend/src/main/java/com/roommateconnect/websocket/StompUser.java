package com.roommateconnect.websocket;

import java.security.Principal;

final class StompUser implements Principal {

    private final String name;

    StompUser(String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }
}