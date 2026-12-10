package org.example;

import org.junit.Test;

public class ObepTest {
    @Test(timeout = 30000)
    public void septCommandesEtRefusDuServeurV1() throws Exception {
        VerificationObep.main(new String[0]);
    }
}
