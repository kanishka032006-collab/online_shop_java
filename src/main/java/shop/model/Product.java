package shop.model;

public record Product(int id, int categoryId, String categoryName, String name,
                      String description, long price, int stock, boolean active) {}
