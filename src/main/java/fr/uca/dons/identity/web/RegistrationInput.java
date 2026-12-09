package fr.uca.dons.identity.web;

import fr.uca.dons.identity.domain.Username;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.hateoas.InputType;

record RegistrationInput(
    @NotNull @Pattern(regexp = Username.RULE) String username,
    @NotBlank @Size(max = 60) String displayName,
    @NotNull @Size(min = 8, max = 72) @MaxUtf8Bytes(72) @InputType("password") String password) {}
