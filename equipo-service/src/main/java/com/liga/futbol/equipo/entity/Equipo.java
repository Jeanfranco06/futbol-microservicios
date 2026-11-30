package com.liga.futbol.equipo.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "equipos")
public class Equipo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    @Column(length = 120)
    private String estadio;

    @Column(length = 100)
    private String ciudad;

    @Column(name = "director_tecnico", length = 120)
    private String directorTecnico;

    public Equipo() {
    }

    public Equipo(String nombre, String estadio, String ciudad, String directorTecnico) {
        this.nombre = nombre;
        this.estadio = estadio;
        this.ciudad = ciudad;
        this.directorTecnico = directorTecnico;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getEstadio() {
        return estadio;
    }

    public void setEstadio(String estadio) {
        this.estadio = estadio;
    }

    public String getCiudad() {
        return ciudad;
    }

    public void setCiudad(String ciudad) {
        this.ciudad = ciudad;
    }

    public String getDirectorTecnico() {
        return directorTecnico;
    }

    public void setDirectorTecnico(String directorTecnico) {
        this.directorTecnico = directorTecnico;
    }
}
