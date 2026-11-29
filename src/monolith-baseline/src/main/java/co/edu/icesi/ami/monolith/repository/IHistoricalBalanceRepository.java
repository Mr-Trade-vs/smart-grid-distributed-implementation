package co.edu.icesi.ami.monolith.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import co.edu.icesi.ami.monolith.model.HistoricalBalance;

@Repository
public interface  IHistoricalBalanceRepository extends JpaRepository<HistoricalBalance, Long> {
    
    List<HistoricalBalance> findByMonthOrderByLoseRateDesc(int month);

    List<HistoricalBalance> findByCircuitIdOrderByMonthAsc(String circuitId);

    void deleteByMonth(int month);

}
