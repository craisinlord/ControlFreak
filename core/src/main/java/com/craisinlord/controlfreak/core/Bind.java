package com.craisinlord.controlfreak.core;

public final class Bind {
    public enum Place { ANY, GAME, GUI, OTHER }

    public enum Behaviour { NORMAL, TOGGLE, PRESS_RELEASE }

    public final String id;
    public final String name;
    public final String category;
    public final String modName;
    public final Place place;
    public final String placeLabel;
    public final Combo modDefault;
    public Combo current;
    public String keyLabel = "";
    public String keyOnlyLabel = "";
    public Places.Guess guess;
    public Behaviour behaviour = Behaviour.NORMAL;
    public boolean held;
    public String locationLabel = "";

    public Bind(String id, String name, String category, String modName, Place place, String placeLabel, Combo modDefault, Combo current) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.modName = modName;
        this.place = place;
        this.placeLabel = placeLabel;
        this.modDefault = modDefault;
        this.current = current;
    }

    public static Bind simple(String id, String category, Place place, Combo current) {
        return new Bind(id, id, category, category, place, place.name(), current, current);
    }

    public boolean placesOverlap(Bind other) {
        if (this.place == Place.ANY || other.place == Place.ANY) {
            return true;
        }
        if (this.place == Place.OTHER || other.place == Place.OTHER) {
            return this.placeLabel.equals(other.placeLabel) || this.place == other.place;
        }
        return this.place == other.place;
    }

    @Override
    public String toString() {
        return this.id;
    }
}
