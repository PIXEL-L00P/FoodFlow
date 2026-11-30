package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.FoodCondition;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The food inspection form: how the food was, and an optional note. */
public class InspectionForm {

    // The dropdown choice. Spring turns the text "GOOD" into FoodCondition.GOOD; an empty choice stays null.
    @NotNull(message = "Please choose the condition of the food")
    private FoodCondition foodCondition;

    @Size(max = 500, message = "The note must be at most 500 characters")
    private String notes;

    public FoodCondition getFoodCondition() { return foodCondition; }
    public void setFoodCondition(FoodCondition foodCondition) { this.foodCondition = foodCondition; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
