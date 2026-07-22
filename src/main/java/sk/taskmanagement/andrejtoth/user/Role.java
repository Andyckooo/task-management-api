package sk.taskmanagement.andrejtoth.user;

/**
 * Rola používateľa. Do DB sa ukladá ako text ({@code @Enumerated(EnumType.STRING)}),
 * preto je názov konštanty súčasťou dátového kontraktu — premenovanie by znamenalo migráciu.
 *
 * <p>Zámerne bez prefixu {@code ROLE_}: ten je detail Spring Security a doména oň nemá
 * zavadzať. Prefix doplní až {@code CustomUserDetailsService} pri stavaní authorities.
 */
public enum Role {

    ADMIN,
    USER
}
