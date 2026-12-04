package shop.model;

public record Order(int id, String customer, long total, String status, String paymentMethod,
                    String paymentRef, String address, String createdAt) {}
