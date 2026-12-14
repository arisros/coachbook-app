package com.coachbook.frontend.master;

public record Customer(
        Long customerId,
        String customerNumber,
        String customerName,
        String email,
        String phoneNumber,
        String dateOfBirth,
        String gender,
        String address,
        String photoUrl) {

    public static Customer blank() {
        return new Customer(null, null, null, null, null, null, null, null, null);
    }
}
