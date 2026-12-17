package com.krishicommons.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Languages the commons holds content in. Kept as data rather than an enum because the
 * set grows as communities join — a knowledge commons for India that only works in
 * English is not serving the people whose knowledge it is trying to preserve.
 */
@Entity
@Table(name = "languages")
public class Language {

    @Id
    public String code;

    public String name;

    public String nativeName;

    public boolean active = true;

    /** Display order, so the sign-in and composer lists stay predictable. */
    public int position;

    public Language() {
    }

    public Language(String code, String name, String nativeName, int position) {
        this.code = code;
        this.name = name;
        this.nativeName = nativeName;
        this.position = position;
    }
}
