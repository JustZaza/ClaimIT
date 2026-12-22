package com.claimit.service;

import com.claimit.domain.Enums.Role;
import com.claimit.entity.Customer;
import com.claimit.entity.Policy;
import com.claimit.entity.User;
import com.claimit.exception.ApiException;
import com.claimit.repository.CustomerRepository;
import com.claimit.repository.PolicyRepository;
import com.claimit.repository.UserRepository;
import com.claimit.security.AppUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Accounts, customer profiles and policies. */
@Service
@Transactional
public class RecordsService {
    private final UserRepository users;
    private final CustomerRepository customers;
    private final PolicyRepository policies;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public RecordsService(UserRepository users, CustomerRepository customers, PolicyRepository policies,
                          PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.customers = customers;
        this.policies = policies;
        this.encoder = encoder;
        this.audit = audit;
    }

    public void register(Register r) {
        User user = createUser(r.email(), r.password(), Role.CUSTOMER);
        customers.save(new Customer(user, r.name().trim(), user.getEmail(), r.phone()));
        audit.record(user.getId(), "REGISTERED", "USER", user.getId(), null);
    }

    public UserView createStaff(AppUser actor, NewStaff r) {
        if (r.role() == Role.CUSTOMER) throw ApiException.badRequest("Choose a staff role.");
        User user = createUser(r.email(), r.password(), r.role());
        audit.record(actor.id(), "STAFF_CREATED", "USER", user.getId(), r.role().name());
        return UserView.from(user);
    }

    public UserView changeStaff(AppUser actor, Long id, StaffChange change) {
        User user = users.findById(id).filter(u -> u.getRole() != Role.CUSTOMER)
                .orElseThrow(ApiException::notFound);
        if (user.getId().equals(actor.id())) throw ApiException.badRequest("You cannot change your own account.");
        if (change.role() == Role.CUSTOMER) throw ApiException.badRequest("Choose a staff role.");
        user.setRole(change.role());
        user.setEnabled(change.enabled());
        audit.record(actor.id(), "STAFF_CHANGED", "USER", id, change.role() + " enabled=" + change.enabled());
        return UserView.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserView> staff() {
        return users.findByRoleNotOrderByEmail(Role.CUSTOMER).stream().map(UserView::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UserView> officers() {
        return staff().stream().filter(u -> u.role() == Role.OFFICER && u.enabled()).toList();
    }

    @Transactional(readOnly = true)
    public PageView<CustomerView> customers(int page) {
        var result = customers.findAll(PageRequest.of(Math.max(page, 0), 20, Sort.by("name", "id")));
        return new PageView<>(result.map(CustomerView::from).getContent(), result.getNumber(),
                result.getTotalPages(), result.getTotalElements());
    }

    public CustomerView createCustomer(AppUser actor, NewCustomer r) {
        Customer c = customers.save(new Customer(null, r.name().trim(), normalise(r.email()), r.phone()));
        audit.record(actor.id(), "CUSTOMER_CREATED", "CUSTOMER", c.getId(), null);
        return CustomerView.from(c);
    }

    /** Updates contact details only; the sign-in email address is not changed. */
    public CustomerView updateCustomer(AppUser actor, Long id, NewCustomer r) {
        Customer c = customers.findById(id).orElseThrow(ApiException::notFound);
        c.update(r.name().trim(), normalise(r.email()), r.phone());
        audit.record(actor.id(), "CUSTOMER_UPDATED", "CUSTOMER", id, null);
        return CustomerView.from(c);
    }

    public PolicyView createPolicy(AppUser actor, NewPolicy r) {
        if (r.endDate().isBefore(r.startDate())) {
            throw ApiException.badRequest("The end date must not be before the start date.");
        }
        String number = r.policyNumber().trim().toUpperCase(Locale.ROOT);
        if (policies.existsByPolicyNumber(number)) throw ApiException.conflict("That policy number is already used.");
        Customer customer = customers.findById(r.customerId()).orElseThrow(ApiException::notFound);
        Policy p = policies.save(new Policy(customer, number, r.type(), r.startDate(), r.endDate(),
                r.coverageLimit()));
        audit.record(actor.id(), "POLICY_CREATED", "POLICY", p.getId(), null);
        return PolicyView.from(p);
    }

    public PolicyView changePolicyStatus(AppUser actor, Long id, PolicyStatusChange change) {
        Policy p = policies.findById(id).orElseThrow(ApiException::notFound);
        p.setStatus(change.status());
        audit.record(actor.id(), "POLICY_STATUS", "POLICY", id, change.status().name());
        return PolicyView.from(p);
    }

    @Transactional(readOnly = true)
    public List<PolicyView> policiesOfCustomer(Long customerId) {
        return policies.findByCustomerIdOrderByPolicyNumber(customerId).stream().map(PolicyView::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PolicyView> ownPolicies(AppUser user) {
        return policiesOfCustomer(customerFor(user).getId());
    }

    @Transactional(readOnly = true)
    public Customer customerFor(AppUser user) {
        return customers.findByUserId(user.id()).orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public Me me(AppUser user) {
        String name = customers.findByUserId(user.id()).map(Customer::getName).orElse(user.getUsername());
        return new Me(user.id(), user.getUsername(), user.role(), name);
    }

    private User createUser(String email, String password, Role role) {
        String address = normalise(email);
        // BCrypt only reads the first 72 bytes.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("That password is too long.");
        }
        if (users.existsByEmail(address)) throw ApiException.conflict("That email address is already registered.");
        return users.save(new User(address, encoder.encode(password), role));
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
