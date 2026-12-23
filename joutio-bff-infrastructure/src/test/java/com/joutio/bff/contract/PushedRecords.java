package com.joutio.bff.contract;

import java.util.List;

/** Les records qu'un contrat décrit en plus de ses routes REST : ceux que ses clients reçoivent par STOMP. */
record PushedRecords(List<Class<?>> types) {

    static PushedRecords none() {
        return new PushedRecords(List.of());
    }
}
