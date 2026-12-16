package com.prova.progress;

import com.prova.auth.CurrentUser;
import com.prova.progress.ProgressDtos.ProgressView;
import com.prova.progress.ProgressDtos.UnitView;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "progress")
public class ProgressController {

    private final ProgressService service;

    /** The lesson path with the caller's state per lesson (locked, open, completed). */
    @GetMapping("/v1/units")
    public List<UnitView> units() {
        return service.units(CurrentUser.id());
    }

    @GetMapping("/v1/progress")
    public ProgressView progress() {
        return service.progress(CurrentUser.id());
    }
}
