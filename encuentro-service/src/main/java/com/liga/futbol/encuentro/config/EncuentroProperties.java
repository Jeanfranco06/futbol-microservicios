package com.liga.futbol.encuentro.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

@Component
@RefreshScope
@ConfigurationProperties(prefix = "liga.encuentro")
public class EncuentroProperties {

    private int golesMaximosPermitidos = 25;
    private String mensaje = "Registro oficial de encuentros de la Liga";

    public int getGolesMaximosPermitidos() {
        return golesMaximosPermitidos;
    }

    public void setGolesMaximosPermitidos(int golesMaximosPermitidos) {
        this.golesMaximosPermitidos = golesMaximosPermitidos;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }
}
