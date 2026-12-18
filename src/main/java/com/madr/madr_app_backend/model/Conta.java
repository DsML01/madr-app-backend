package com.madr.madr_app_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "conta")
@Getter
@Setter
@NoArgsConstructor

public class Conta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cont_cd_id")
    private Long id;

    @Column(name = "cont_nm_username", nullable = false, unique = true)
    private String username;

    @Column(name = "cont_tx_email", nullable = false, unique = true)
    private String email;

    @Column(name = "cont_tx_senha", nullable = false)
    private String senha;
}
