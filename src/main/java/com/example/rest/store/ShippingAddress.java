package com.example.rest.store;

import jakarta.persistence.Embeddable;

/** Địa chỉ giao hàng – {@code @Embeddable}: các cột nằm luôn trong bảng {@code orders}. */
@Embeddable
public class ShippingAddress {

    private String street;
    private String city;
    private String zipCode;

    protected ShippingAddress() {
    }

    public ShippingAddress(String street, String city, String zipCode) {
        this.street = street;
        this.city = city;
        this.zipCode = zipCode;
    }

    public String getStreet() {
        return street;
    }

    public String getCity() {
        return city;
    }

    public String getZipCode() {
        return zipCode;
    }
}
