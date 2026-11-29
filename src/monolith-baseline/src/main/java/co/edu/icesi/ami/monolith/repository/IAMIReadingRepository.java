package co.edu.icesi.ami.monolith.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import co.edu.icesi.ami.monolith.model.AMIReading;

@Repository 
public interface  IAMIReadingRepository extends JpaRepository<AMIReading, Long> {
    
}
