package com.swapkart.config;

import com.swapkart.entity.Category;
import com.swapkart.entity.Product;
import com.swapkart.entity.User;
import com.swapkart.enums.AccountStatus;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import com.swapkart.enums.Role;
import com.swapkart.repository.CategoryRepository;
import com.swapkart.repository.ProductRepository;
import com.swapkart.repository.UserRepository;
import com.swapkart.service.CategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedCategories();
        seedAdminIfConfigured();
        if (appProperties.getSeed().isDemoData() && productRepository.count() == 0) {
            seedSampleMarketplaceData();
        }
    }

    private void seedCategories() {
        List<CategorySeed> defaults = List.of(
                new CategorySeed("Electronics", "bi-cpu", "Audio, cameras, gadgets, and consumer electronics", 1),
                new CategorySeed("Mobiles", "bi-phone", "Smartphones, tablets, and mobile accessories", 2),
                new CategorySeed("Computers and Laptops", "bi-laptop", "Laptops, desktops, monitors, and peripherals", 3),
                new CategorySeed("Vehicles", "bi-car-front", "Motorcycles, scooters, cars, and automotive gear", 4),
                new CategorySeed("Bicycles", "bi-bicycle", "Road bikes, mountain bikes, e-bikes, and cycling gear", 5),
                new CategorySeed("Furniture", "bi-lamp", "Sofas, desks, chairs, tables, and home decor", 6),
                new CategorySeed("Home Appliances", "bi-house-gear", "Kitchen appliances, air purifiers, washers, and more", 7),
                new CategorySeed("Books", "bi-book", "Fiction, academic textbooks, comics, and collectibles", 8),
                new CategorySeed("Clothing", "bi-bag", "Apparel, footwear, jackets, and fashion accessories", 9),
                new CategorySeed("Sports Equipment", "bi-trophy", "Fitness gear, cricket, badminton, and outdoor sports", 10),
                new CategorySeed("Musical Instruments", "bi-music-note-beamed", "Guitars, keyboards, drums, and studio equipment", 11),
                new CategorySeed("Other", "bi-grid", "Everything else ready for a smart swap", 12)
        );
        for (CategorySeed seed : defaults) {
            String slug = CategoryService.toSlug(seed.name());
            if (!categoryRepository.existsBySlugIgnoreCase(slug)) {
                categoryRepository.save(Category.builder()
                        .name(seed.name())
                        .slug(slug)
                        .iconClass(seed.icon())
                        .description(seed.desc())
                        .displayOrder(seed.order())
                        .active(true)
                        .build());
            }
        }
    }

    private void seedAdminIfConfigured() {
        String adminEmail = appProperties.getSeed().getAdminEmail();
        String adminPass = appProperties.getSeed().getAdminPassword();
        if (adminEmail == null || adminEmail.isBlank() || adminPass == null || adminPass.isBlank()) {
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(adminEmail.trim())) {
            return;
        }
        userRepository.save(User.builder()
                .fullName("SwapKart Administrator")
                .email(adminEmail.trim().toLowerCase())
                .passwordHash(passwordEncoder.encode(adminPass))
                .role(Role.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .city("Bengaluru")
                .state("Karnataka")
                .locationName("Bengaluru HQ")
                .latitude(12.9716)
                .longitude(77.5946)
                .build());
        log.info("Initialized admin account for {}", adminEmail);
    }

    private void seedSampleMarketplaceData() {
        log.info("Seeding sample SwapKart marketplace listings (SWAPKART_SEED_DEMO_DATA=true)...");
        String demoPassword = appProperties.getSeed().getAdminPassword().isBlank()
                ? "SwapKart123"
                : appProperties.getSeed().getAdminPassword();

        User aarav = upsertUser("Aarav Sharma", "aarav@swapkart.local", demoPassword,
                "Bengaluru", "Karnataka", "Indiranagar, Bengaluru", 12.9784, 77.6408, "Cyclist and gadget enthusiast.");
        User priya = upsertUser("Priya Nair", "priya@swapkart.local", demoPassword,
                "Bengaluru", "Karnataka", "Koramangala, Bengaluru", 12.9352, 77.6245, "Photographer and musician looking for sustainable swaps.");
        User rohan = upsertUser("Rohan Verma", "rohan@swapkart.local", demoPassword,
                "Bengaluru", "Karnataka", "HSR Layout, Bengaluru", 12.9121, 77.6446, "Software engineer upgrading my home studio.");

        Map<String, Category> cats = categoryRepository.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(Category::getName, c -> c));

        createSeedProduct(aarav, cats.get("Bicycles"), cats.get("Computers and Laptops"),
                "Trek Marlin 5 Mountain Bike",
                "Well-maintained 2023 Trek Marlin 5 MTB with hydraulic disc brakes, 29-inch wheels, and Shimano drivetrain. Recently serviced and ready for trails or city commutes.",
                new BigDecimal("28000.00"), ProductCondition.LIKE_NEW, "Laptop, MacBook, iPad Pro",
                "Indiranagar, Bengaluru", "Bengaluru", "Karnataka", 12.9784, 77.6408, true);

        createSeedProduct(priya, cats.get("Computers and Laptops"), cats.get("Bicycles"),
                "Dell Inspiron 14 Laptop (i5, 16GB)",
                "Slim 14-inch aluminum laptop with 12th Gen Intel Core i5, 16GB RAM, and 512GB NVMe SSD. Battery holds 7+ hours easily. Ideal for coding, college, or remote work.",
                new BigDecimal("31000.00"), ProductCondition.GOOD, "Bicycle, Mountain Bike, Road Bike",
                "Koramangala, Bengaluru", "Bengaluru", "Karnataka", 12.9352, 77.6245, true);

        createSeedProduct(rohan, cats.get("Musical Instruments"), cats.get("Electronics"),
                "Yamaha F310 Acoustic Guitar",
                "Classic dreadnought acoustic guitar in warm spruce finish. Includes padded gig bag, capo, tuner, and fresh phosphor bronze strings.",
                new BigDecimal("8500.00"), ProductCondition.LIKE_NEW, "Headphones, Sony Speaker, Kindle",
                "HSR Layout, Bengaluru", "Bengaluru", "Karnataka", 12.9121, 77.6446, true);

        createSeedProduct(aarav, cats.get("Electronics"), cats.get("Musical Instruments"),
                "Sony WH-1000XM4 Headphones",
                "Industry-leading active noise cancelling wireless headphones with carrying case and original charging cable. Crystal-clear audio and strong battery life.",
                new BigDecimal("14500.00"), ProductCondition.LIKE_NEW, "Acoustic Guitar, Mechanical Keyboard, Monitor",
                "Indiranagar, Bengaluru", "Bengaluru", "Karnataka", 12.9784, 77.6408, true);

        createSeedProduct(priya, cats.get("Home Appliances"), cats.get("Furniture"),
                "De'Longhi Espresso Coffee Maker",
                "Compact 15-bar pump espresso machine with manual milk frother wand. Makes rich lattes and cappuccinos. Descaled and spotless.",
                new BigDecimal("11500.00"), ProductCondition.GOOD, "Study Desk, Bookshelf, Ergonomic Chair",
                "Koramangala, Bengaluru", "Bengaluru", "Karnataka", 12.9352, 77.6245, false);

        createSeedProduct(rohan, cats.get("Furniture"), cats.get("Sports Equipment"),
                "Ergonomic Mesh Office Chair",
                "Adjustable lumbar support, breathable mesh backrest, 3D armrests, and smooth silent casters. Great condition from a smoke-free home office.",
                new BigDecimal("9500.00"), ProductCondition.GOOD, "Badminton Kit, Dumbbells, Coffee Maker",
                "HSR Layout, Bengaluru", "Bengaluru", "Karnataka", 12.9121, 77.6446, false);

        createSeedProduct(aarav, cats.get("Books"), cats.get("Books"),
                "Programming Classics Bundle (5 Books)",
                "Hardcover/paperback bundle including Clean Code, Designing Data-Intensive Applications, Refactoring, Pragmatic Programmer, and Effective Java.",
                new BigDecimal("3500.00"), ProductCondition.LIKE_NEW, "Fiction Box Set, Sci-Fi Novels, Kindle",
                "Indiranagar, Bengaluru", "Bengaluru", "Karnataka", 12.9784, 77.6408, false);

        createSeedProduct(priya, cats.get("Mobiles"), cats.get("Electronics"),
                "Apple iPad Air (4th Gen, 64GB)",
                "Sky Blue iPad Air with sharp Liquid Retina display, Touch ID, and magnetic folio cover. Zero scratches, used primarily for digital sketching.",
                new BigDecimal("26000.00"), ProductCondition.GOOD, "Mirrorless Camera, Laptop, Smartwatch",
                "Koramangala, Bengaluru", "Bengaluru", "Karnataka", 12.9352, 77.6245, true);
    }

    private User upsertUser(String name, String email, String rawPassword, String city, String state,
                            String location, double lat, double lon, String bio) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> userRepository.save(User.builder()
                .fullName(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(Role.USER)
                .accountStatus(AccountStatus.ACTIVE)
                .city(city)
                .state(state)
                .locationName(location)
                .latitude(lat)
                .longitude(lon)
                .bio(bio)
                .build()));
    }

    private void createSeedProduct(User owner, Category category, Category preferredCategory, String name,
                                   String desc, BigDecimal value, ProductCondition condition, String preferredItems,
                                   String location, String city, String state, double lat, double lon, boolean featured) {
        if (category == null) return;
        productRepository.save(Product.builder()
                .owner(owner)
                .category(category)
                .preferredCategory(preferredCategory)
                .name(name)
                .description(desc)
                .estimatedValue(value)
                .condition(condition)
                .preferredExchangeItems(preferredItems)
                .locationName(location)
                .city(city)
                .state(state)
                .latitude(lat)
                .longitude(lon)
                .status(ProductStatus.AVAILABLE)
                .featured(featured)
                .build());
    }

    private record CategorySeed(String name, String icon, String desc, int order) {
    }
}
