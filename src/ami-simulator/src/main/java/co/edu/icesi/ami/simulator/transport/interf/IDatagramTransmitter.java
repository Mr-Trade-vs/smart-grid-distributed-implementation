package co.edu.icesi.ami.simulator.transport.interf;

import co.edu.icesi.ami.shared.model.DatagramAMI;

public interface  IDatagramTransmitter {
    
    void sendDatagram(DatagramAMI datagram) throws Exception;
}
