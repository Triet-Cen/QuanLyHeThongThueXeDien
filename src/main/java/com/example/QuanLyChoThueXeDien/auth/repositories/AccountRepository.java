package com.example.QuanLyChoThueXeDien.auth.repositories;

import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;


public interface AccountRepository extends JpaRepository<Account,Integer> {
    Optional <Account> findByEmail(String email);
    boolean existsByEmail(String email);

    @Query("select a.accountId from Account a where upper(a.role) = 'ADMIN' and upper(a.status) = 'ACTIVE'")
    List<Integer> findActiveAdminAccountIds();

    @Query("select a.status from Account a where a.email = :email")
    Optional<String> findStatusByEmail(@Param("email") String email);
}
