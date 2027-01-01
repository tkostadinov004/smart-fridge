package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.BatchDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeEventDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockRuleDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeEventRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeViewService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class FridgeViewServiceImpl implements FridgeViewService {

    private final StockService stock;
    private final FridgeEventRepository events;
    private final Clock clock;

    public FridgeViewServiceImpl(StockService stock, FridgeEventRepository events, Clock clock) {
        this.stock = stock;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public List<StockDetailsDTO> stock(UUID householdId) {
        return stock.levels(householdId).stream().map(level -> new StockDetailsDTO(level.product().getId(),
                level.product().getName(), level.product().getCategory(), level.product().getUnit(),
                level.product().getVessel(), level.quantity(), level.fullQuantity(), level.onOrder(), level.isLow(),
                level.nearestExpiry(), level.daysLeft(), StockRuleDetailsDTO.from(level.rule()),
                level.batches().stream().map(BatchDTO::from).toList())).toList();
    }

    @Override
    public List<FridgeEventDTO> events(UUID householdId) {
        return events.findSince(householdId, clock.instant().minus(Duration.ofDays(30))).stream().limit(200)
                .map(FridgeEventDTO::from)
                .toList();
    }
}
