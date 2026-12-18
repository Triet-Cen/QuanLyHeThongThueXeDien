package com.example.QuanLyChoThueXeDien.VehicleModel.repositories;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImage;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImageType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VehicleModelImageRepository extends JpaRepository<VehicleModelImage, Integer> {

    @Query("""
            select i from VehicleModelImage i join fetch i.vehicleModel m
            where (:keyword is null or lower(m.modelName) like lower(concat('%', :keyword, '%')))
              and (:modelId is null or m.modelId = :modelId)
              and (:type is null or i.imageType = :type)
            order by m.modelName, i.imageType, i.imageId
            """)
    List<VehicleModelImage> search(@Param("keyword") String keyword,
                                   @Param("modelId") Integer modelId,
                                   @Param("type") VehicleModelImageType type);

    List<VehicleModelImage> findByVehicleModel_ModelIdOrderByImageIdAsc(Integer modelId);

    @EntityGraph(attributePaths = "vehicleModel")
    Optional<VehicleModelImage> findWithModelByImageId(Integer imageId);

    boolean existsByImageUrl(String imageUrl);
}
