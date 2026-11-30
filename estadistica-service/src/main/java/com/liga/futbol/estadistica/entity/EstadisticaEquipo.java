package com.liga.futbol.estadistica.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "estadisticas_equipo")
public class EstadisticaEquipo {

    @Id
    @Column(name = "equipo_id")
    private Long equipoId;

    @Column(name = "nombre_equipo", nullable = false, length = 100)
    private String nombreEquipo;

    @Column(name = "partidos_jugados", nullable = false)
    private int partidosJugados = 0;

    @Column(nullable = false)
    private int ganados = 0;

    @Column(nullable = false)
    private int empatados = 0;

    @Column(nullable = false)
    private int perdidos = 0;

    @Column(name = "goles_favor", nullable = false)
    private int golesFavor = 0;

    @Column(name = "goles_contra", nullable = false)
    private int golesContra = 0;

    @Column(name = "diferencia_goles", nullable = false)
    private int diferenciaGoles = 0;

    @Column(nullable = false)
    private int puntos = 0;

    public EstadisticaEquipo() {
    }

    public EstadisticaEquipo(Long equipoId, String nombreEquipo) {
        this.equipoId = equipoId;
        this.nombreEquipo = nombreEquipo;
    }

    public void aplicarResultado(int gf, int gc, int ptsVictoria, int ptsEmpate, int ptsDerrota) {
        this.partidosJugados++;
        this.golesFavor += gf;
        this.golesContra += gc;
        this.diferenciaGoles = this.golesFavor - this.golesContra;
        if (gf > gc) {
            this.ganados++;
            this.puntos += ptsVictoria;
        } else if (gf == gc) {
            this.empatados++;
            this.puntos += ptsEmpate;
        } else {
            this.perdidos++;
            this.puntos += ptsDerrota;
        }
    }

    public Long getEquipoId() {
        return equipoId;
    }

    public void setEquipoId(Long equipoId) {
        this.equipoId = equipoId;
    }

    public String getNombreEquipo() {
        return nombreEquipo;
    }

    public void setNombreEquipo(String nombreEquipo) {
        this.nombreEquipo = nombreEquipo;
    }

    public int getPartidosJugados() {
        return partidosJugados;
    }

    public void setPartidosJugados(int partidosJugados) {
        this.partidosJugados = partidosJugados;
    }

    public int getGanados() {
        return ganados;
    }

    public void setGanados(int ganados) {
        this.ganados = ganados;
    }

    public int getEmpatados() {
        return empatados;
    }

    public void setEmpatados(int empatados) {
        this.empatados = empatados;
    }

    public int getPerdidos() {
        return perdidos;
    }

    public void setPerdidos(int perdidos) {
        this.perdidos = perdidos;
    }

    public int getGolesFavor() {
        return golesFavor;
    }

    public void setGolesFavor(int golesFavor) {
        this.golesFavor = golesFavor;
    }

    public int getGolesContra() {
        return golesContra;
    }

    public void setGolesContra(int golesContra) {
        this.golesContra = golesContra;
    }

    public int getDiferenciaGoles() {
        return diferenciaGoles;
    }

    public void setDiferenciaGoles(int diferenciaGoles) {
        this.diferenciaGoles = diferenciaGoles;
    }

    public int getPuntos() {
        return puntos;
    }

    public void setPuntos(int puntos) {
        this.puntos = puntos;
    }
}
