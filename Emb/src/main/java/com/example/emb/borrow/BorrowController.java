package com.example.emb.borrow;

import com.example.emb.entity.Browtable;
import com.example.emb.service.exception.LeftNotEnoughException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for the transactional equipment borrowing state machine.
 */
@RestController
@RequestMapping("/api/v1/borrows")
public class BorrowController {

    private final BorrowStateMachineService borrowStateMachineService;

    public BorrowController(BorrowStateMachineService borrowStateMachineService) {
        this.borrowStateMachineService = borrowStateMachineService;
    }

    public record CreateBorrowRequest(int equipmentId, long stuId, int qty) {
    }

    @GetMapping
    public ResponseEntity<List<Browtable>> listBorrows(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Long stuId) {
        return ResponseEntity.ok(borrowStateMachineService.listBorrows(status, stuId));
    }

    @PostMapping
    public ResponseEntity<Browtable> submitBorrow(@RequestBody CreateBorrowRequest request) {
        Browtable created = borrowStateMachineService.submitBorrow(
                request.equipmentId(), request.stuId(), request.qty());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<Browtable> approveBorrow(@PathVariable int id) {
        return ResponseEntity.ok(borrowStateMachineService.approveBorrow(id));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<Browtable> rejectBorrow(@PathVariable int id) {
        return ResponseEntity.ok(borrowStateMachineService.rejectBorrow(id));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<Browtable> returnBorrow(@PathVariable int id) {
        return ResponseEntity.ok(borrowStateMachineService.returnBorrow(id));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Browtable> cancelBorrow(@PathVariable int id) {
        return ResponseEntity.ok(borrowStateMachineService.cancelBorrow(id));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("state", 400, "message", ex.getMessage()));
    }

    @ExceptionHandler({IllegalStateException.class, LeftNotEnoughException.class})
    public ResponseEntity<Map<String, Object>> handleConflict(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("state", 409, "message", ex.getMessage()));
    }
}
