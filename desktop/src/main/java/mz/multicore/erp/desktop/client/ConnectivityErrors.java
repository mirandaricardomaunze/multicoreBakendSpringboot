package mz.multicore.erp.desktop.client;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;

/**
 * Distinguishes "the server did not respond" (network down, timeout, gateway unavailable) from "the server responded
 * and refused". Only the first case authorises the offline contingency circuits (POS and withdrawal slip).
 */
public final class ConnectivityErrors {

    private ConnectivityErrors() {
    }

    public static boolean isConnectivityError(Throwable t) {
        Throwable curr = t;
        while (curr != null) {
            if (curr instanceof ConnectException
                    || curr instanceof SocketTimeoutException
                    || curr instanceof UnknownHostException
                    || curr.getClass().getName().contains("HttpTimeoutException")
                    || curr.getClass().getName().contains("ResourceAccessException")) {
                return true;
            }
            String msg = curr.getMessage() != null ? curr.getMessage().toLowerCase(Locale.ROOT) : "";
            if (msg.contains("connection refused")
                    || msg.contains("connect timed out")
                    || msg.contains("read timed out")
                    || msg.contains("failed to connect")
                    || msg.contains("network is unreachable")
                    || msg.contains("503")
                    || msg.contains("502")
                    || msg.contains("504")) {
                return true;
            }
            curr = curr.getCause();
        }
        return false;
    }
}
