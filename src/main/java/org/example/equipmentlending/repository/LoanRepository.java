package org.example.equipmentlending.repository;

import java.util.List;
import java.time.LocalDate;
import org.example.equipmentlending.model.Student;
import org.example.equipmentlending.model.Item;
import org.example.equipmentlending.model.Staff;
import java.util.Optional;
import org.example.equipmentlending.model.Loan;

public interface LoanRepository {
    List<Loan> findByStudentId(int studentId);
    void save(Loan loan);
    Optional<Loan> findById(int loandId);
    void insert(Loan loan);

    // Repositories that support database-generated identifiers override this method.
    default Loan insertNew(Student student, Item item, Staff staff, LocalDate borrowDate) {
        throw new UnsupportedOperationException("Generated loan IDs are not supported by this repository.");
    }
}
