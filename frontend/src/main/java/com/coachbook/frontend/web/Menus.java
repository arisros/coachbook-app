package com.coachbook.frontend.web;

import java.util.List;

// The navigation of each area. A page that is not built yet stays visible but is marked, so nothing leads to a 404.
public final class Menus {

    public record Item(String id, String label, String icon, String href, boolean ready) {}

    public record Group(String title, List<Item> items) {}

    private Menus() {}

    public static List<Group> admin() {
        return List.of(
                new Group(null, List.of(new Item("dashboard", "Dashboard", "i-home", "/admin", true))),
                new Group(
                        "Master",
                        List.of(
                                new Item("sport", "Olahraga", "i-ball", "/admin/sport", false),
                                new Item("venue", "Lapangan", "i-court", "/admin/venue", false),
                                new Item("coach", "Coach", "i-whistle", "/admin/coach", false),
                                new Item("customer", "Pelanggan", "i-user", "/admin/customer", false))),
                new Group(
                        "Transaksi",
                        List.of(
                                new Item("package", "Paket latihan", "i-box", "/admin/paket", false),
                                new Item("booking", "Booking", "i-ticket", "/admin/booking", false),
                                new Item("payment", "Pembayaran", "i-card", "/admin/pembayaran", false))));
    }

    public static List<Group> coach() {
        return List.of(new Group(
                null,
                List.of(
                        new Item("schedule", "Jadwal saya", "i-calendar", "/coach/jadwal", true),
                        new Item("packages", "Paket saya", "i-box", "/coach/paket", false))));
    }

    public static List<Item> topbar() {
        return List.of(
                new Item("packages", "Paket", "i-box", "/paket", false),
                new Item("nearest", "Coach terdekat", "i-pin", "/coach-terdekat", false),
                new Item("bookings", "Booking saya", "i-ticket", "/me/booking", true));
    }
}
