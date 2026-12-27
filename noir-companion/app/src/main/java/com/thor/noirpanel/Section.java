package com.thor.noirpanel;

/** NoirTV's sections, each with a colour and a shape of its own. The first is the one in the middle. */
enum Section {
    HOME("Inicio", 0xFFFF5A4E, 0xFFE50914, 9, 0.08f),
    LIVE("En Vivo", 0xFFFF7A90, 0xFFE0305A, 4, 0.10f),
    MOVIES("Películas", 0xFFFFB052, 0xFFD9771A, 6, 0.08f),
    SERIES("Series", 0xFFB48CFF, 0xFF7A45E0, 5, 0.09f),
    SPORTS("Deportes", 0xFF63DC92, 0xFF1F9D57, 8, 0.07f),
    ANIME("Anime", 0xFFFF8FD0, 0xFFD43F9C, 3, 0.09f),
    KIDS("Infantil", 0xFFFFD95C, 0xFFE3A008, 6, 0.09f),
    LIBRARY("Biblioteca", 0xFF80B4FF, 0xFF2F72DD, 5, 0.10f),
    SEARCH("Buscar", 0xFF5FDBE2, 0xFF17929C, 7, 0.07f);

    final String label;
    final int light, main, petals;
    final float depth;

    Section(String label, int light, int main, int petals, float depth) {
        this.label = label;
        this.light = light;
        this.main = main;
        this.petals = petals;
        this.depth = depth;
    }
}
