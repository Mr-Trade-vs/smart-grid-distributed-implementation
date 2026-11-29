package co.edu.icesi.ami.monolith.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import co.edu.icesi.ami.monolith.model.AMIAlert;

@Repository 
public interface IAMIAlertRepository extends JpaRepository<AMIAlert, Long> {
    
    List<AMIAlert> findByTransformerId(String transformerId);
    List<AMIAlert> findByPriority(String priority);

}
