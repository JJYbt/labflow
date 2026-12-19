package com.labflow.upload;

import com.labflow.auth.Auth;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class UploadController {
    private final Auth auth;
    private final Uploads uploads;

    public UploadController(Auth auth, Uploads uploads) {
        this.auth = auth;
        this.uploads = uploads;
    }

    @PostMapping("/uploads")
    Object upload(@RequestParam MultipartFile file, HttpServletRequest request) throws Exception {
        return uploads.save(file, auth.user(request));
    }
}
