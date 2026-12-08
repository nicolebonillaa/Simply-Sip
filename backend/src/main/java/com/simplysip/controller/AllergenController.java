package com.simplysip.controller;

import com.simplysip.model.Allergen;
import com.simplysip.repository.AllergenRepository;
import com.simplysip.util.AllergenNames;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RestController
@RequestMapping("/api/allergens")
public class AllergenController {

    private final AllergenRepository allergenRepository;

    public AllergenController(AllergenRepository allergenRepository) {
        this.allergenRepository = allergenRepository;
    }

    public record AllergenOption(Long id, String name) {}

    /** Show only recognized allergen labels, grouped across historical aliases. */
    @GetMapping
    public List<AllergenOption> getAll() {
        Map<String, AllergenOption> options = new TreeMap<>();
        for (Allergen allergen : allergenRepository.findAllByOrderByNameAsc()) {
            for (String name : AllergenNames.labels(allergen.getName())) {
                options.putIfAbsent(name, new AllergenOption(allergen.getId(), name));
            }
        }
        return List.copyOf(options.values());
    }
}
