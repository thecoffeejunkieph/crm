package ph.thecoffeejunkie.crm.accounting;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Reads: all staff. Writes: ADMIN and ACCOUNTANT (SecurityConfig). */
@RestController
@RequestMapping("/api/accounting/categories")
class CategoryController {

    private final AccountService service;

    CategoryController(AccountService service) {
        this.service = service;
    }

    @GetMapping
    List<CategoryResponse> listCategories() {
        return service.categories();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CategoryResponse createCategory(@Valid @RequestBody CategoryRequest req) {
        return service.createCategory(req);
    }

    @PutMapping("/{id}")
    CategoryResponse updateCategory(@PathVariable long id, @Valid @RequestBody CategoryRequest req) {
        return service.updateCategory(id, req);
    }

    @PostMapping("/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archiveCategory(@PathVariable long id) {
        service.archiveCategory(id);
    }
}
