package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.FoodType;
import com.foodflow.foodflow_server.model.QuantityUnit;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * The provider's "Post a donation" / "Edit donation" form.
 *
 * The annotations check each box ALONE (filled in, not too long, a positive number). The rules that
 * compare times with each other or with "now" (expiry in the future, window inside the time before
 * expiry, ...) are in DonationService.findTimeProblems, because they involve several fields.
 *
 * TIMES: the page uses <input type="datetime-local">, a date + time picker built into the browser
 * (no JavaScript needed). It sends text like "2026-11-22T19:30". @DateTimeFormat tells Spring that
 * exact pattern, so it can turn the text into a LocalDateTime (and back, to refill the form).
 *
 * Double / wrapper types (not double): an empty box becomes null, so @NotNull shows a clear message.
 */
public class DonationForm {

    /** The datetime-local format, used by every time field below. */
    public static final String TIME_PATTERN = "yyyy-MM-dd'T'HH:mm";

    @NotBlank(message = "Please enter the food's name")
    @Size(max = 100, message = "At most 100 characters")
    private String foodName;

    @NotNull(message = "Please choose a food type")
    private FoodType foodType;

    @NotNull(message = "Please enter the quantity")
    @Positive(message = "The quantity must be more than 0")
    @DecimalMax(value = "100000", message = "That quantity is too large")
    private Double quantity;

    @NotNull(message = "Please choose a unit")
    private QuantityUnit quantityUnit;

    /** Optional: packaged food may not have a preparation time. */
    @DateTimeFormat(pattern = TIME_PATTERN)
    private LocalDateTime preparationTime;

    @NotNull(message = "Please enter when the food expires")
    @DateTimeFormat(pattern = TIME_PATTERN)
    private LocalDateTime expiryTime;

    @Size(max = 255, message = "At most 255 characters")
    private String packagingDetails;

    @Size(max = 500, message = "At most 500 characters")
    private String handlingDetails;

    @NotBlank(message = "Please enter the area (recipients filter by it)")
    @Size(max = 100, message = "At most 100 characters")
    private String area;

    @NotBlank(message = "Please enter the exact pickup address")
    @Size(max = 255, message = "At most 255 characters")
    private String pickupLocation;

    @NotNull(message = "Please enter when pickup can start")
    @DateTimeFormat(pattern = TIME_PATTERN)
    private LocalDateTime pickupStartTime;

    @NotNull(message = "Please enter the pickup deadline")
    @DateTimeFormat(pattern = TIME_PATTERN)
    private LocalDateTime pickupDeadline;

    public String getFoodName() { return foodName; }
    public void setFoodName(String foodName) { this.foodName = foodName; }
    public FoodType getFoodType() { return foodType; }
    public void setFoodType(FoodType foodType) { this.foodType = foodType; }
    public Double getQuantity() { return quantity; }
    public void setQuantity(Double quantity) { this.quantity = quantity; }
    public QuantityUnit getQuantityUnit() { return quantityUnit; }
    public void setQuantityUnit(QuantityUnit quantityUnit) { this.quantityUnit = quantityUnit; }
    public LocalDateTime getPreparationTime() { return preparationTime; }
    public void setPreparationTime(LocalDateTime preparationTime) { this.preparationTime = preparationTime; }
    public LocalDateTime getExpiryTime() { return expiryTime; }
    public void setExpiryTime(LocalDateTime expiryTime) { this.expiryTime = expiryTime; }
    public String getPackagingDetails() { return packagingDetails; }
    public void setPackagingDetails(String packagingDetails) { this.packagingDetails = packagingDetails; }
    public String getHandlingDetails() { return handlingDetails; }
    public void setHandlingDetails(String handlingDetails) { this.handlingDetails = handlingDetails; }
    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }
    public String getPickupLocation() { return pickupLocation; }
    public void setPickupLocation(String pickupLocation) { this.pickupLocation = pickupLocation; }
    public LocalDateTime getPickupStartTime() { return pickupStartTime; }
    public void setPickupStartTime(LocalDateTime pickupStartTime) { this.pickupStartTime = pickupStartTime; }
    public LocalDateTime getPickupDeadline() { return pickupDeadline; }
    public void setPickupDeadline(LocalDateTime pickupDeadline) { this.pickupDeadline = pickupDeadline; }
}
