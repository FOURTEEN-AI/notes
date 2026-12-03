package de.fourteen.notes.application;

class Probe {
  int f(int a, int b, int c, int d, int e, int g, int h) {
    int x = 0;
    for (int i = 0; i < a; i++) { if (i > b) { if (i > c) { if (i > d) { if (i > e) { if (i > g) { x += h; } else { x -= h; } } } } } }
    for (int i = 0; i < a; i++) { if (i > b) { if (i > c) { if (i > d) { x++; } else if (i > e) { x--; } } } }
    while (x > 100) { if (x % 2 == 0) { x /= 2; } else if (x % 3 == 0) { x /= 3; } else { x--; } }
    return x;
  }
}
