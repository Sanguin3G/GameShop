package io.github.sanguin3g.gameshop.account;

import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    public AccountService(AccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean usernameTaken(String username) {
        return accounts.existsByUsernameIgnoreCase(username.strip());
    }

    @Transactional
    public Account register(RegistrationForm form) {
        if (usernameTaken(form.username())) {
            throw new AccountException("That username is already taken.");
        }
        return accounts.save(new Account(form.username(), passwordEncoder.encode(form.password()), Role.CUSTOMER));
    }

    @Transactional
    public void changePassword(String username, PasswordChangeForm form) {
        Account account = byUsername(username);
        if (!passwordEncoder.matches(form.currentPassword(), account.getPasswordHash())) {
            throw new AccountException("Your current password is not correct.");
        }
        account.changePasswordHash(passwordEncoder.encode(form.newPassword()));
    }

    public Account byUsername(String username) {
        return accounts.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new AccountException("No account named " + username));
    }

    public List<Account> all() {
        return accounts.findAllByOrderByRoleAscUsernameAsc();
    }

    /** Admins can promote or demote others, but not themselves (so the shop never loses its last admin by accident). */
    @Transactional
    public void changeRole(Long accountId, Role role, String actingUsername) {
        Account account = byId(accountId);
        if (account.getUsername().equalsIgnoreCase(actingUsername)) {
            throw new AccountException("You can't change your own role.");
        }
        account.changeRole(role);
    }

    /** Deletes an account and, through the database's ON DELETE CASCADE, its orders. */
    @Transactional
    public void delete(Long accountId, String actingUsername) {
        Account account = byId(accountId);
        if (account.getUsername().equalsIgnoreCase(actingUsername)) {
            throw new AccountException("You can't remove your own account.");
        }
        accounts.delete(account);
    }

    private Account byId(Long id) {
        return accounts.findById(id).orElseThrow(() -> new AccountException("No account with id " + id));
    }
}
