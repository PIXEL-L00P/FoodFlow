package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.AccountForm;
import com.foodflow.foodflow_server.dto.ProviderRegisterForm;
import com.foodflow.foodflow_server.dto.RecipientRegisterForm;
import com.foodflow.foodflow_server.dto.RegisterRequest;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.dto.TypeOption;
import com.foodflow.foodflow_server.dto.UserResponse;
import com.foodflow.foodflow_server.dto.VerificationDetails;
import com.foodflow.foodflow_server.model.OrganizationType;
import com.foodflow.foodflow_server.model.ProviderType;
import com.foodflow.foodflow_server.service.AccountVerificationService;
import com.foodflow.foodflow_server.service.AuthService;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.DocumentStorageService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Public registration, with the verification rules.
 *
 * Without JavaScript a page can't show or hide fields when a dropdown changes, so the user
 * chooses step by step, and each page shows exactly the fields needed:
 *   /register                           -> food provider or recipient?
 *   /register/provider                  -> which kind of provider? (restaurant, event, volunteer, ...)
 *   /register/provider?type=VOLUNTEER   -> the form for that kind
 *   /register/recipient (?type=...)     -> the same for recipients
 *                                          the account created (+ "Send a new code", "Start again")
 *   /register/done                      -> result (ACTIVE, or waiting for administrator review)
 *
 * The forms use enctype="multipart/form-data" so a document (PDF/JPG/PNG) can be uploaded with
 * the other fields, still without JavaScript.
 */
@Controller
public class RegisterController {

    // The cards on the "choose your type" pages, in display order: value, name, what this type must provide,
    // and whether it can become active automatically (false = an administrator always reviews it).
    private static final List<TypeOption> PROVIDER_TYPES = List.of(
            new TypeOption("RESTAURANT_HOTEL_CAFE", "Restaurant, hotel, or café", "Trade license number.", true),
            new TypeOption("CATERING_SERVICE", "Catering service", "Trade license number.", true),
            new TypeOption("EVENT_ORGANIZER", "Event organizer",
                    "Trade license, or event details and a supporting document.", true),
            new TypeOption("VOLUNTEER", "Volunteer", "NID and a reference person or NGO.", false),
            new TypeOption("OTHER", "Other food provider", "Short description and supporting document.", false));

    private static final List<TypeOption> RECIPIENT_TYPES = List.of(
            new TypeOption("NGO", "NGO", "NGO registration number.", true),
            new TypeOption("COMMUNITY_ORGANIZATION", "Community organization",
                    "Registration number, or a description and supporting document.", true),
            new TypeOption("OTHER", "Other (charity, shelter, ...)",
                    "Registration number, or a description and supporting document.", true),
            new TypeOption("VOLUNTEER", "Volunteer", "NID and a reference person or NGO.", false));


    private final AccountVerificationService verificationService;
    private final DocumentStorageService documentStorage;
    private final AuthService authService;

    public RegisterController(AccountVerificationService verificationService, DocumentStorageService documentStorage,
                              AuthService authService) {
        this.verificationService = verificationService;
        this.documentStorage = documentStorage;
        this.authService = authService;
    }

    @GetMapping("/register")
    public String chooseRole() {
        return "auth/register-choose";
    }

    // ---------- Food provider ----------

    /** Without ?type -> the type cards; with ?type=X -> the form for X. */
    @GetMapping("/register/provider")
    public String providerForm(@RequestParam(required = false) ProviderType type, Model model) {
        if (type == null) {
            addTypePage(model, "Choose your provider type", "/register/provider", PROVIDER_TYPES);
            return "auth/register-type";
        }
        ProviderRegisterForm form = new ProviderRegisterForm();
        form.setProviderType(type);
        model.addAttribute("form", form);
        return "auth/register-provider";
    }

    @PostMapping("/register/provider")
    public String registerProvider(@Valid @ModelAttribute("form") ProviderRegisterForm form, BindingResult result,
                                   @RequestParam(value = "document", required = false) MultipartFile document,
                                   RedirectAttributes redirect, Model model) {
        if (form.getProviderType() == null) {
            return "redirect:/register/provider"; // the hidden type was removed: start again
        }
        VerificationDetails details = form.toVerificationDetails();
        Map<String, String> problems = verificationService.findProviderProblems(
                form.getProviderType(), form.getLicenseNumber(), details, DocumentStorageService.hasFile(document));
        return handle(form, form.toRegisterRequest(), details, problems, document, result, redirect, model,
                "auth/register-provider");
    }

    // ---------- Recipient ----------

    @GetMapping("/register/recipient")
    public String recipientForm(@RequestParam(required = false) OrganizationType type, Model model) {
        if (type == null) {
            addTypePage(model, "Choose your recipient type", "/register/recipient", RECIPIENT_TYPES);
            return "auth/register-type";
        }
        RecipientRegisterForm form = new RecipientRegisterForm();
        form.setOrganizationType(type);
        model.addAttribute("form", form);
        return "auth/register-recipient";
    }

    @PostMapping("/register/recipient")
    public String registerRecipient(@Valid @ModelAttribute("form") RecipientRegisterForm form, BindingResult result,
                                    @RequestParam(value = "document", required = false) MultipartFile document,
                                    RedirectAttributes redirect, Model model) {
        if (form.getOrganizationType() == null) {
            return "redirect:/register/recipient";
        }
        VerificationDetails details = form.toVerificationDetails();
        Map<String, String> problems = verificationService.findRecipientProblems(
                form.getOrganizationType(), form.getRegistrationNumber(), details, DocumentStorageService.hasFile(document));
        return handle(form, form.toRegisterRequest(), details, problems, document, result, redirect, model,
                "auth/register-recipient");
    }

    // ---------- Result page ----------

    /** Shows the result passed by the redirect. Opened directly (no result), it goes to /register. */
    @GetMapping("/register/done")
    public String done(Model model) {
        if (!model.containsAttribute("account")) {
            return "redirect:/register";
        }
        return "auth/register-done";
    }

    // ---------- Shared steps for both forms ----------

    /**
     * 1. passwords match?  2. type-specific problems -> next to their inputs  3. file acceptable?
     * 4. any error -> same page again  5. save the file  6. create the account (AuthService.register)
     * 7. on a rule error, delete the saved file again and show the message; otherwise -> the result page.
     */
    private String handle(AccountForm form, RegisterRequest request, VerificationDetails details,
                          Map<String, String> problems, MultipartFile document, BindingResult result,
                          RedirectAttributes redirect, Model model, String formPage) {
        if (!form.passwordsMatch()) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match");
        }
        // Show each type-specific problem next to its input. The file is not a form field,
        // so its message goes into a separate "documentError" for the page.
        String documentError = documentStorage.findProblem(document);
        problems.forEach((field, message) -> {
            if (AccountVerificationService.DOCUMENT.equals(field)) {
                model.addAttribute("documentError", message);
            } else if (!result.hasFieldErrors(field)) {
                result.rejectValue(field, "required", message);
            }
        });
        if (documentError != null) {
            model.addAttribute("documentError", documentError);
        }

        boolean hasErrors = result.hasErrors() || model.containsAttribute("documentError");
        if (hasErrors) {
            // Browsers never refill a file input (for safety), so remind the user to choose it again.
            if (DocumentStorageService.hasFile(document)) {
                model.addAttribute("chooseFileAgain", true);
            }
            return formPage;
        }

        // The form is valid: save the document, then create the account (rules, BCrypt, automatic check).
        StoredDocument stored = null;
        try {
            if (DocumentStorageService.hasFile(document)) {
                stored = documentStorage.store(document);
            }
            UserResponse account = authService.register(request, details, stored);
            redirect.addFlashAttribute("account", account); // only the safe DTO travels on
            return "redirect:/register/done";
        } catch (BusinessRuleException e) {
            documentStorage.delete(stored); // don't keep a file for an account that wasn't created
            model.addAttribute("error", e.getMessage());
            return formPage;
        } catch (IOException e) {
            model.addAttribute("error", "The document could not be saved. Please try again.");
            return formPage;
        }
    }

    private void addTypePage(Model model, String heading, String baseUrl, List<TypeOption> options) {
        model.addAttribute("heading", heading);
        model.addAttribute("baseUrl", baseUrl);
        model.addAttribute("options", options);
    }
}
