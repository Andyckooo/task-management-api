package sk.taskmanagement.andrejtoth.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import sk.taskmanagement.andrejtoth.user.Role;

/**
 * Vstup pre {@code PUT /api/users/{id}} — používa ho rovnako self-service update (USER mení
 * seba) aj ADMIN update ľubovoľného účtu. Pravidlá, ktoré pole smie kto meniť, vyhodnocuje
 * výhradne {@code UserService}, DTO samo o sebe rozdiel medzi rolami nepozná.
 *
 * @param password ak je {@code null} alebo po orezaní prázdne, pôvodné heslo ostáva
 *                  nezmenené a {@code UserService} ho nerehashuje (kontrola prázdnosti je
 *                  v service, lebo {@code @Size} reťazec zo samých medzier neodhalí). Inak
 *                  musí mať aspoň 8 znakov — {@code @Size} hodnotu {@code null} preskočí,
 *                  takže "vynechať pole" a "vynútiť minimálnu dĺžku" fungujú súčasne bez
 *                  vlastného validátora.
 * @param role      zmena roly je vyhradená pre ADMIN (bezpečnostné pravidlo 1). Pole je tu
 *                  zámerne prítomné pre oba prípady použitia — ak ho vyplní iný než ADMIN,
 *                  {@code UserService} požiadavku odmietne (403), nie ticho ignoruje, rovnako
 *                  ako pri cudzom {@code ownerId} v úlohách (R4).
 */
public record UpdateUserRequest(

        @NotBlank
        String firstName,

        @NotBlank
        String surname,

        @NotBlank
        @Email
        String email,

        @Size(min = 8)
        String password,

        Role role
) {
}
