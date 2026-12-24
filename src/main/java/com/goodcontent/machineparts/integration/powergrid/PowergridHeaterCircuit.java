package com.goodcontent.machineparts.integration.powergrid;

/** Update the existing native resistor in place, without replacing the electrical network. */
public interface PowergridHeaterCircuit {
    void manufacturing$setHeaterResistance(float ohms);
}
