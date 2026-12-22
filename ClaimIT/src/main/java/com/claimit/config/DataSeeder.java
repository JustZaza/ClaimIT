package com.claimit.config;

import com.claimit.domain.Enums.PolicyType;
import com.claimit.domain.Enums.Role;
import com.claimit.entity.Customer;
import com.claimit.entity.Policy;
import com.claimit.entity.User;
import com.claimit.repository.CustomerRepository;
import com.claimit.repository.PolicyRepository;
import com.claimit.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

/** Synthetic accounts and policies for the "demo" profile only. Never enable it on a real deployment. */
@Component
@Profile("demo")
public class DataSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final CustomerRepository customers;
    private final PolicyRepository policies;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String password;

    public DataSeeder(UserRepository users, CustomerRepository customers, PolicyRepository policies,
                      PasswordEncoder encoder, Clock clock,
                      @Value("${insureflow.demo-password}") String password) {
        this.users = users;
        this.customers = customers;
        this.policies = policies;
        this.encoder = encoder;
        this.clock = clock;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail("admin@demo.test")) return;
        user("admin@demo.test", Role.ADMIN);
        user("manager@demo.test", Role.MANAGER);
        user("officer@demo.test", Role.OFFICER);
        LocalDate today = LocalDate.now(clock);

        Customer thandi = customer("thandi@demo.test", "Thandi Demo");
        policy(thandi, "MOT-1001", PolicyType.MOTOR, today.minusMonths(10), "250000");
        policy(thandi, "HOM-1002", PolicyType.HOME, today.minusMonths(6), "900000");

        Customer sipho = customer("sipho@demo.test", "Sipho Demo");
        policy(sipho, "MOT-2001", PolicyType.MOTOR, today.minusDays(12), "180000");
        policy(sipho, "TRV-2002", PolicyType.TRAVEL, today.minusMonths(2), "40000");
    }

    private User user(String email, Role role) {
        return users.save(new User(email, encoder.encode(password), role));
    }

    private Customer customer(String email, String name) {
        return customers.save(new Customer(user(email, Role.CUSTOMER), name, email, null));
    }

    private void policy(Customer customer, String number, PolicyType type, LocalDate start, String limit) {
        policies.save(new Policy(customer, number, type, start, start.plusYears(1).minusDays(1),
                new BigDecimal(limit)));
    }
}
