package com.swapkart.repository;

import com.swapkart.entity.Product;
import com.swapkart.enums.ProductCondition;
import com.swapkart.enums.ProductStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("SELECT DISTINCT p FROM Product p LEFT JOIN FETCH p.images LEFT JOIN FETCH p.owner LEFT JOIN FETCH p.category LEFT JOIN FETCH p.preferredCategory WHERE p.id = :id")
    Optional<Product> findDetailedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids ORDER BY p.id ASC")
    List<Product> findAllByIdInForUpdate(@Param("ids") Collection<Long> ids);

    List<Product> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<Product> findByOwnerIdAndStatusOrderByCreatedAtDesc(Long ownerId, ProductStatus status);

    long countByOwnerId(Long ownerId);

    long countByOwnerIdAndStatus(Long ownerId, ProductStatus status);

    long countByStatus(ProductStatus status);

    long countByCategoryId(Long categoryId);

    @Query("""
            SELECT p FROM Product p
            WHERE p.status = :status
            AND (:q IS NULL OR :q = ''
                OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(p.description) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(COALESCE(p.preferredExchangeItems, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:categoryId IS NULL OR p.category.id = :categoryId)
            AND (:condition IS NULL OR p.condition = :condition)
            AND (:minPrice IS NULL OR p.estimatedValue >= :minPrice)
            AND (:maxPrice IS NULL OR p.estimatedValue <= :maxPrice)
            AND (:location IS NULL OR :location = ''
                OR LOWER(COALESCE(p.city, '')) LIKE LOWER(CONCAT('%', :location, '%'))
                OR LOWER(COALESCE(p.state, '')) LIKE LOWER(CONCAT('%', :location, '%'))
                OR LOWER(COALESCE(p.locationName, '')) LIKE LOWER(CONCAT('%', :location, '%')))
            AND (:excludeOwnerId IS NULL OR p.owner.id <> :excludeOwnerId)
            """)
    Page<Product> searchProducts(
            @Param("status") ProductStatus status,
            @Param("q") String q,
            @Param("categoryId") Long categoryId,
            @Param("condition") ProductCondition condition,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("location") String location,
            @Param("excludeOwnerId") Long excludeOwnerId,
            Pageable pageable);

    @Query("""
            SELECT p FROM Product p
            WHERE (:q IS NULL OR :q = ''
                OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(p.owner.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(COALESCE(p.city, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:status IS NULL OR p.status = :status)
            AND (:categoryId IS NULL OR p.category.id = :categoryId)
            ORDER BY p.createdAt DESC
            """)
    Page<Product> adminSearchProducts(
            @Param("q") String q,
            @Param("status") ProductStatus status,
            @Param("categoryId") Long categoryId,
            Pageable pageable);

    @Query("""
            SELECT p FROM Product p
            WHERE p.status = com.swapkart.enums.ProductStatus.AVAILABLE
            AND p.featured = true
            ORDER BY p.createdAt DESC
            """)
    List<Product> findFeaturedAvailable(Pageable pageable);

    @Query("""
            SELECT p FROM Product p
            WHERE p.status = com.swapkart.enums.ProductStatus.AVAILABLE
            ORDER BY p.createdAt DESC
            """)
    List<Product> findRecentAvailable(Pageable pageable);

    @Query("""
            SELECT p FROM Product p
            WHERE p.status = com.swapkart.enums.ProductStatus.AVAILABLE
            AND p.latitude IS NOT NULL AND p.longitude IS NOT NULL
            AND p.latitude BETWEEN :minLat AND :maxLat
            AND p.longitude BETWEEN :minLon AND :maxLon
            AND (:categoryId IS NULL OR p.category.id = :categoryId)
            """)
    List<Product> findAvailableInBoundingBox(
            @Param("minLat") double minLat,
            @Param("maxLat") double maxLat,
            @Param("minLon") double minLon,
            @Param("maxLon") double maxLon,
            @Param("categoryId") Long categoryId);

    @Query("""
            SELECT p FROM Product p
            WHERE p.status = com.swapkart.enums.ProductStatus.AVAILABLE
            AND p.owner.id <> :ownerId
            AND p.owner.accountStatus = com.swapkart.enums.AccountStatus.ACTIVE
            ORDER BY p.createdAt DESC
            """)
    List<Product> findCandidateMatches(@Param("ownerId") Long ownerId, Pageable pageable);

    @Query("SELECT p.category.name, COUNT(p) FROM Product p GROUP BY p.category.name ORDER BY COUNT(p) DESC")
    List<Object[]> countProductsByCategory();
}
