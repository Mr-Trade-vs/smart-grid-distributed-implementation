package co.edu.icesi.ami.simulator.transport.impl;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;

import co.edu.icesi.ami.shared.model.DatagramAMI;
import co.edu.icesi.ami.simulator.transport.interf.IDatagramTransmitter;

/**
 * Reliable Messaging en el borde (Gateway): si el envío falla, reintenta con backoff
 * exponencial y jitter (100 ms, 200 ms, 400 ms, ...). Solo se da por perdido tras agotar
 * los reintentos. El servidor deduplica por (meter_id, timestamp, event_code), así que un
 * reintento de algo que sí llegó no genera duplicados.
 */
public class ReliableTransmitter implements IDatagramTransmitter {

    private final IDatagramTransmitter delegate;
    private final int maxRetries;
    private final long baseBackoffMs;
    private final LongAdder retries = new LongAdder();

    public ReliableTransmitter(IDatagramTransmitter delegate, int maxRetries, long baseBackoffMs) {
        this.delegate = delegate;
        this.maxRetries = Math.max(0, maxRetries);
        this.baseBackoffMs = baseBackoffMs;
    }

    @Override
    public int sendDatagram(DatagramAMI datagram) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            if (attempt > 0) {
                retries.increment();
                long wait = baseBackoffMs * (1L << (attempt - 1));
                Thread.sleep(wait + ThreadLocalRandom.current().nextLong(wait / 2 + 1));
            }
            try {
                return delegate.sendDatagram(datagram);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw e;
            } catch (Exception e) {
                last = e;
            }
        }
        throw last;
    }

    public long getRetries() {
        return retries.sum();
    }
}
