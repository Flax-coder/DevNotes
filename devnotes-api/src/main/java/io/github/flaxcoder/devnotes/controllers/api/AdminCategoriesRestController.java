package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import io.github.flaxcoder.devnotes.dtos.api.CategoryDto;
import io.github.flaxcoder.devnotes.models.Category;
import io.github.flaxcoder.devnotes.services.CategoryService;

@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoriesRestController {

    private final CategoryService categoryService;

    public AdminCategoriesRestController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryDto> getAll() {
        return categoryService.readAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto create(@RequestBody CategoryDto dto, Principal principal) {
        Category model = new Category();
        model.setName(dto.getName());
        return categoryService.create(model, principal, null);
    }

    @PutMapping("/{id}")
    public CategoryDto update(@PathVariable Long id, @RequestBody CategoryDto dto) {
        Category model = new Category();
        model.setName(dto.getName());
        return categoryService.update(id, model, null);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        categoryService.delete(id);
    }
}
