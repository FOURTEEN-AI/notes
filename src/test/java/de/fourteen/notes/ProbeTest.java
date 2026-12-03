package de.fourteen.notes;

class ProbeTest {
  int f(int a, int b, int c, int d, int e, int g, int h) {
    int x = 0;
    for (int i = 0; i < a; i++) { if (i > b) { if (i > c) { if (i > d) { if (i > e) { if (i > g) { x += h; } else { x -= h; } } } } } }
    return x;
  }
}
