package co.edu.icesi.ami.simulator.transport.interf;

import co.edu.icesi.ami.shared.model.DatagramAMI;

/** Envía un datagrama R12 al endpoint de ingesta. Lanza excepción si la respuesta no es 2xx. */
public interface IDatagramTransmitter {

    /** @return código HTTP recibido (siempre 2xx si no lanza excepción) */
    int sendDatagram(DatagramAMI datagram) throws Exception;
}
