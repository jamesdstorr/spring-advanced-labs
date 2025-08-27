package dev.jstorr.labs.concurrency.domain.service;

import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Service that simulates CPU-heavy work by repeatedly hashing data using SHA-256.
 */
@Service
public class CpuBoundService {

    /**
     * Performs repeated SHA-256 hashing on the input string for a given number of rounds.
     *
     * @param input  the input string to hash
     * @param rounds the number of times to apply SHA-256 hashing
     * @return the final hash as a hexadecimal string after the specified rounds
     */
    public String crunch(String input, int rounds) {
        try {
            // Use SHA-256 MessageDigest to simulate CPU-intensive work
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            // Convert input string to bytes using UTF-8 encoding
            byte[] data = input.getBytes(StandardCharsets.UTF_8);
            for (int i = 0; i < rounds; i++) {

                //Observe the threads being used to execute the task
                if(i==0){
                    System.out.printf("Task running on thread: %s%n", Thread.currentThread().getName());
                }
                // Each round applies SHA-256 hashing again on the previous output
                data = md.digest(data);
            }
            // Convert the final byte array to a hex string for readable output
            return HexFormat.of().formatHex(data);
        } catch (Exception e) {
            // Wrap any exceptions in a RuntimeException to avoid checked exceptions
            throw new RuntimeException(e);
        }
    }
}
