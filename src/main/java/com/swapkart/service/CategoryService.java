package com.swapkart.service;

import com.swapkart.dto.category.CategoryDto;
import com.swapkart.entity.Category;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ConflictException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.CategoryRepository;
import com.swapkart.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final DtoMapper dtoMapper;

    @Transactional(readOnly = true)
    public List<CategoryDto> getActiveCategories() {
        return categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
                .map(c -> dtoMapper.toCategoryDto(c, productRepository.countByCategoryId(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> getAllCategories() {
        return categoryRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(c -> dtoMapper.toCategoryDto(c, productRepository.countByCategoryId(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Category getEntityById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
    }

    @Transactional
    public CategoryDto createCategory(CategoryDto.SaveRequest req) {
        String name = req.getName().trim();
        String slug = toSlug(name);
        if (categoryRepository.existsByNameIgnoreCase(name) || categoryRepository.existsBySlugIgnoreCase(slug)) {
            throw new ConflictException("A category with this name already exists.");
        }
        Category category = Category.builder()
                .name(name)
                .slug(slug)
                .description(req.getDescription() != null ? req.getDescription().trim() : null)
                .iconClass(req.getIconClass() != null && !req.getIconClass().isBlank() ? req.getIconClass().trim() : "bi-tag")
                .active(req.isActive())
                .displayOrder(req.getDisplayOrder() != null ? req.getDisplayOrder() : 0)
                .build();
        category = categoryRepository.save(category);
        return dtoMapper.toCategoryDto(category, 0L);
    }

    @Transactional
    public CategoryDto updateCategory(Long id, CategoryDto.SaveRequest req) {
        Category category = getEntityById(id);
        String name = req.getName().trim();
        String slug = toSlug(name);
        categoryRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ConflictException("Another category already uses this name.");
            }
        });
        category.setName(name);
        category.setSlug(slug);
        category.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        if (req.getIconClass() != null && !req.getIconClass().isBlank()) {
            category.setIconClass(req.getIconClass().trim());
        }
        category.setActive(req.isActive());
        if (req.getDisplayOrder() != null) {
            category.setDisplayOrder(req.getDisplayOrder());
        }
        category = categoryRepository.save(category);
        return dtoMapper.toCategoryDto(category, productRepository.countByCategoryId(category.getId()));
    }

    @Transactional
    public void deleteCategory(Long id) {
        Category category = getEntityById(id);
        long count = productRepository.countByCategoryId(id);
        if (count > 0) {
            throw new BadRequestException("Cannot delete category containing " + count + " products. Deactivate it instead.");
        }
        categoryRepository.delete(category);
    }

    public static String toSlug(String input) {
        return input.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s-]", "")
                .trim()
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-");
    }
}
