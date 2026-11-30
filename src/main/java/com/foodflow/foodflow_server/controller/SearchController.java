package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.model.FoodType;
import com.foodflow.foodflow_server.service.SearchService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * The recipients' "Find donations" page. URL: /donations
 *
 * The search form uses method="get", so the filters travel in the address, e.g.
 * /donations?area=Dhanmondi&foodType=BAKERY. Spring copies them into the parameters below.
 *
 * Later: only logged-in recipient organizations may open this page.
 */
@Controller
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    /**
     * @param area     the typed area (optional)
     * @param foodType the dropdown choice (optional). Spring turns the text "BAKERY" into
     *                 FoodType.BAKERY automatically; an empty choice ("All types") becomes null.
     */
    @GetMapping("/donations")
    public String search(@RequestParam(required = false) String area,
                         @RequestParam(required = false) FoodType foodType,
                         Model model) {
        // Model = the box of data handed to the Thymeleaf page.
        model.addAttribute("donations", searchService.searchAvailable(area, foodType));
        model.addAttribute("foodTypes", FoodType.values()); // the dropdown options
        model.addAttribute("area", area);                   // keeps what the user typed
        model.addAttribute("foodType", foodType);           // keeps the chosen type selected
        return "search/donations";
    }

    /**
     * One donation's details page. URL: /donations/5 ({id} is a "path variable": Spring copies the
     * 5 from the address into the id parameter).
     * If the donation does not exist or is not visible any more (claimed, expired, too little time
     * left), we answer 404; Spring then shows templates/error/404.html.
     */
    @GetMapping("/donations/{id}")
    public String details(@PathVariable Long id, Model model) {
        model.addAttribute("donation", searchService.findVisibleDetails(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "search/donation-details";
    }
}
