package com.example.shop.service;

import com.example.shop.entity.Store;
import com.example.shop.exception.ApiException;
import com.example.shop.security.AuthUser;
import org.springframework.http.HttpStatus;

final class Access {
    private Access() {}

    /** Sirf store ka owner (ya admin) aage badh sakta hai. */
    static void requireOwner(Store store, AuthUser user) {
        boolean owner = store.getOwner().getId().equals(user.id());
        if (!owner && !"ADMIN".equals(user.role())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your store.");
        }
    }
}
