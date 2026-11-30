package com.foodflow.foodflow_server.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/**
 * When someone uploads a file bigger than the limit in application.properties, Spring stops the
 * request BEFORE any controller runs and throws MaxUploadSizeExceededException. Without this class
 * the user would see an error page; with it, they are sent back with a clear message.
 *
 * WHERE back to? Several pages upload files (registration documents, distribution proof photos),
 * so we can't always go to /register. The browser sends a "Referer" header with every form: the address
 * of the page the form was on. We send the user back to THAT page, and the page shows the "error" message.
 */
@ControllerAdvice
public class UploadErrorAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String fileTooLarge(HttpServletRequest request, RedirectAttributes redirect) {
        redirect.addFlashAttribute("error", "The file is too large (maximum 5 MB). Please choose a smaller file.");
        return "redirect:" + pageTheFormWasOn(request);
    }

    /**
     * Returns only the PATH (+ ?query) of the Referer, and only if it points to our own website.
     * Why so careful: the Referer is sent by the browser and could be faked. If we redirected to any
     * address in it, someone could use our site to bounce people to a foreign site ("open redirect").
     * Keeping just the path means the redirect always stays on FoodFlow. No usable Referer -> home page.
     */
    private String pageTheFormWasOn(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return "/";
        }
        try {
            URI uri = new URI(referer);
            boolean sameSite = request.getServerName().equalsIgnoreCase(uri.getHost())
                    && request.getServerPort() == (uri.getPort() == -1 ? defaultPort(uri) : uri.getPort());
            String path = uri.getRawPath();
            // "//other.site" would also be read as a foreign address, so a path must start with ONE slash.
            if (!sameSite || path == null || !path.startsWith("/") || path.startsWith("//")) {
                return "/";
            }
            return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
        } catch (Exception e) {
            return "/"; // not a valid address: just go home
        }
    }

    private int defaultPort(URI uri) {
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }
}
