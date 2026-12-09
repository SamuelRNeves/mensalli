package dev.samuelneves.mensalli.asaas;

public class AsaasException extends RuntimeException {

    private final int status;

    public AsaasException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
