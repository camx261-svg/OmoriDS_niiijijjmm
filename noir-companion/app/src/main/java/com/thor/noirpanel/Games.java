package com.thor.noirpanel;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** One for each character. */
final class Games {
    private Games() { }

    static Game of(Section s) {
        switch (s) {
            case ANIME: return new Cat();
            case MOVIES: return new Popcorn();
            case SERIES: return new Sofa();
            case SPORTS: return new Ball();
            case KIDS: return new Bubbles();
            case LIBRARY: return new Worms();
            default: return new Dial();
        }
    }

    /** It follows the finger and likes to be stroked. Up to a point. */
    static final class Cat extends Game {
        private static final float X = 345, Y = 300;

        int strokes;
        private int patience = patience();
        private float stroked, purr, angry, gazeX, gazeY;
        private String complaint = "";

        private static int patience() { return 9 + RANDOM.nextInt(22); }

        @Override void drag(float x, float y, float dx, float dy) {
            if (angry > 0 || distance(x, y, X, Y) > 165) return;
            stroked += Math.hypot(dx, dy);
            purr = 0.5f;
            if (stroked < 130) return;
            stroked = 0;
            strokes++;
            record("caricias", strokes);
            if (strokes < patience) return;
            angry = 1.7f;
            purr = 0;
            complaint = strokes == 1 ? "¡¡YA!!" : "¡¡YA!!|" + pick("¡Eran " + (strokes - 1) + ", no " + strokes + "!", "¡Hasta ahí!", "¡La panza NO!", "¡Yo digo cuándo!");
        }

        @Override void step(float dt) {
            purr = Math.max(0, purr - dt);
            if (angry > 0 && (angry -= dt) <= 0) {
                strokes = 0;
                patience = patience();
            }
            float k = Math.min(1, dt * 9);
            gazeX += (limit((touchX - X) / 200, -1, 1) - gazeX) * k;
            gazeY += (limit((touchY - Y) / 200, -1, 1) - gazeY) * k;
        }

        @Override void draw(Canvas c) {
            boolean mad = angry > 0, happy = purr > 0;
            sky(c, 0xFF3D1256, 0xFFD24A94);
            oval(c, 455, 130, 112, 112, 0x29FFE9C9);
            oval(c, 455, 130, 84, 84, 0xFFFFE9C9);
            for (int i = 0; i < 18; i++)
                oval(c, any(i) * 600, any(i + 40) * 230 + 10, 1.5f + 2 * any(i + 9), 1.5f + 2 * any(i + 9), alpha(0xFFFFFF, 0.4f + 0.35f * sin(t * 4 + i)));
            hill(c, 410, 340, 400, 0xFF4D1240);
            gate(c);
            hill(c, 486, 440, 474, 0xFF2B0826);
            float tail = (mad ? 30 : 14) * sin(t * (mad ? 14 : 4));
            path.rewind();
            path.moveTo(430, 500);
            path.rQuadTo(90 + tail, -6, 74 + tail, -96);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(24);
            c.drawPath(path, line);
            path.rewind();
            path.moveTo(255, h + 20);
            path.cubicTo(255, 400, 300, 380, 345, 380);
            path.cubicTo(390, 380, 435, 400, 435, h + 20);
            fill.setColor(0xFFFFFFFF);
            c.drawPath(path, fill);

            Cast.Pose p = pose();
            p.look = mad ? Cast.Look.ANGRY : happy ? Cast.Look.HAPPY : null;
            p.gazeX = gazeX;
            p.gazeY = gazeY;
            p.turn += mad ? 0 : happy ? 6 * sin(t * 9) : 12 * gazeX;
            p.moveY = happy ? 2 * sin(t * 40) : 0;
            p.up = mad ? 3 + 2 * sin(t * 30) : 0;
            actor(c, X, Y, 302, null);

            for (int i = 0; i < 18; i++) {
                float v = (t * 0.13f + any(i)) % 1;
                piece(c, "petalo", any(i + 70) * 760 - 40 - v * 190, v * 620 - 40, t * 90 + i * 50, 0.8f + 0.7f * any(i + 5), 0xFFFFFFFF, 1);
            }
            if (happy) {
                for (int i = 0; i < 4; i++) {
                    float v = (t * 0.9f + i / 4f) % 1;
                    piece(c, "corazon", 250 + i * 62 + 10 * sin(t * 5 + i), 190 - v * 120, 0, 0.35f + 0.12f * (i % 2), 0xFFFF5A8A, 1 - v);
                }
                words(c, "purrr…", 110, 200, 38, 0xFFFFD6E8);
            }
            if (mad) {
                float cut = part((1.7f - angry) / 0.2f);
                line.setColor(alpha(0xFFFFFF, angry * 2));
                for (int i = 0; i < 4; i++) {
                    line.setStrokeWidth(11 - 2 * Math.abs(i - 1.5f));
                    path.rewind();
                    path.moveTo(200 + i * 46, 110);
                    path.rQuadTo(30 * cut, 90 * cut, -26 * cut, 210 * cut);
                    c.drawPath(path, line);
                }
                say(c, complaint, 140, 200, 22, 250, 280);
            }
            score(c, "" + strokes, "CARICIAS", records.best("caricias"));
        }

        private void hill(Canvas c, float left, float top, float right, int color) {
            path.rewind();
            path.moveTo(-20, left);
            path.quadTo(160, top, 330, right);
            path.quadTo(480, right + 24, w + 20, right - 30);
            path.lineTo(w + 20, h + 20);
            path.lineTo(-20, h + 20);
            fill.setColor(color);
            c.drawPath(path, fill);
        }

        private void gate(Canvas c) {
            path.rewind();
            path.moveTo(0, 252);
            path.quadTo(95, 300, 190, 252);
            path.lineTo(183, 280);
            path.quadTo(95, 300, 7, 280);
            path.close();
            fill.setColor(0xFFD8354F);
            c.drawPath(path, fill);
            box(c, 25, 284, 41, 432, 0, 0xFFD8354F);
            box(c, 149, 284, 165, 432, 0, 0xFFD8354F);
            box(c, 13, 320, 177, 334, 0, 0xFFD8354F);
        }
    }

    /** Touch the bucket and it all goes over Don Claqueta. */
    static final class Popcorn extends Game {
        private static final int MOST = 170, ENOUGH = 34;

        private static final class Corn { float x, y, vx, vy, turn, spin, size, age; }

        int total;
        private final List<Corn> flying = new ArrayList<>(), onHim = new ArrayList<>();
        private float squeeze, talk, shake;
        private String words = "";

        @Override void down(float x, float y) {
            boolean bucket = x < 285 && y > 280;
            if (!bucket) {
                if (distance(x, y, 455, 330) < 170 && talk <= 0) speak(pick("No me toque.", "¿Le parece gracioso?", "Soy crítico, no plato."));
                return;
            }
            squeeze = 1;
            int n = 16 + RANDOM.nextInt(10);
            total += n;
            for (int i = 0; i < n && flying.size() < MOST; i++) {
                Corn k = new Corn();
                k.x = 95 + RANDOM.nextFloat() * 140;
                k.y = 318;
                k.vx = (RANDOM.nextFloat() - 0.32f) * 620;
                k.vy = -520 - RANDOM.nextFloat() * 440;
                k.spin = RANDOM.nextFloat() * 1200 - 600;
                k.size = 0.8f + RANDOM.nextFloat() * 0.6f;
                flying.add(k);
            }
            if (talk <= 0 && RANDOM.nextInt(4) == 0) speak(pick("Encantador.", "Muy maduro.", "Dos estrellas.", "Le falta mantequilla.", "Esto va en la reseña."));
        }

        private void speak(String s) {
            words = s;
            talk = 2.2f;
        }

        @Override void step(float dt) {
            squeeze = Math.max(0, squeeze - dt * 3);
            talk = Math.max(0, talk - dt);
            for (Iterator<Corn> it = flying.iterator(); it.hasNext(); ) {
                Corn k = it.next();
                float before = k.y;
                k.age += dt;
                k.vy += 1800 * dt;
                k.x += k.vx * dt;
                k.y += k.vy * dt;
                k.turn += k.spin * dt;
                // His head goes up to the right; each layer stays on the one before.
                float top = 262 - 0.32f * (k.x - 375) - 1.4f * onHim.size();
                boolean lands = shake <= 0 && k.vy > 0 && k.x > 375 && k.x < 580 && before <= top && k.y > top && onHim.size() < 60;
                if (lands && RANDOM.nextInt(3) > 0) {
                    k.y = top + RANDOM.nextFloat() * 14;
                    onHim.add(k);
                    it.remove();
                } else if (k.y > h + 40) it.remove();
            }
            if (shake > 0) shake = Math.max(0, shake - dt);
            else if (onHim.size() > ENOUGH) {
                shake = 0.9f;
                speak(pick("YA.", "Suficiente.", "¿Terminó?"));
                for (Corn k : onHim) {
                    k.vx = (RANDOM.nextFloat() - 0.5f) * 900;
                    k.vy = -200 - RANDOM.nextFloat() * 400;
                }
                flying.addAll(onHim);
                onHim.clear();
            }
        }

        @Override void draw(Canvas c) {
            sky(c, 0xFF3A1707, 0xFFB45C12);
            path.rewind();
            path.moveTo(w, 40);
            path.lineTo(40, 90);
            path.lineTo(40, 360);
            path.lineTo(w, 90);
            fill.setColor(alpha(0xFFE7B0, 0.2f + 0.03f * sin(t * 40)));
            c.drawPath(path, fill);
            Cast.Pose p = pose();
            p.turn = 3 * sin(t * 0.9) + (shake > 0 ? 16 * sin(t * 45) * shake : 0);
            p.up = talk > 1 ? 2.5f * Math.abs(sin(t * 9)) : 0;
            p.gazeX = -0.8f;
            actor(c, 455, 350, 336, null);
            for (Corn k : onHim) corn(c, k.x, k.y, k.turn, 1.15f);
            float s = 1 - 0.18f * squeeze + 0.015f * sin(t * 12);
            for (int i = 0; i < 8; i++) corn(c, 92 + i * 21, 322 - i % 2 * 10 + (1 - s) * 220, i * 40, 1.15f);
            c.save();
            c.scale(2 - s, s, 165, h);
            bucket(c, 66, 264, 240, 90, 0xFFFFFFFF);
            for (int i = 0; i < 5; i += 2) bucket(c, 66 + i * 39.6f, 66 + (i + 1) * 39.6f, 90 + (i + 1) * 30, 90 + i * 30, 0xFFD8262F);
            c.restore();
            for (Corn k : flying) corn(c, k.x, k.y, k.turn, k.size);
            if (talk > 0) say(c, words, 330, 172, 24, 420, 270);
            score(c, "" + total, "PALOMITAS", 0);
        }

        private void bucket(Canvas c, float left, float right, float lowRight, float lowLeft, int color) {
            path.rewind();
            path.moveTo(left, h - 215);
            path.lineTo(right, h - 215);
            path.lineTo(lowRight, h + 5);
            path.lineTo(lowLeft, h + 5);
            fill.setColor(color);
            c.drawPath(path, fill);
        }

        private void corn(Canvas c, float x, float y, float turn, float size) {
            c.save();
            c.translate(x, y);
            c.rotate(turn);
            c.scale(size, size);
            oval(c, -9, 2, 11, 11, 0xFFFFF6D8);
            oval(c, 8, -6, 12, 12, 0xFFFFF6D8);
            oval(c, 6, 9, 10, 10, 0xFFFFF6D8);
            oval(c, -5, -10, 9, 9, 0xFFFFF6D8);
            oval(c, 1, 0, 5, 5, 0xFFF5B53A);
            c.restore();
        }
    }

    /** Keep Golazo in the air. */
    static final class Ball extends Game {
        private static final float R = 90, GROUND = 425, SIZE = 206;
        private static final int[] CROWD = {0xFFFFFF, 0xFFD95C, 0x8FF0B5, 0x0C5A30};

        int touches;
        float x = 310, y = 190;
        private float vx, vy, turn, spin, since = 9, fallen;
        private boolean started, best;
        private String cry = "";

        @Override void down(float px, float py) {
            if (fallen > 0.7f) {
                fallen = 0;
                touches = 0;
                started = false;
                x = 310;
                y = 190;
                vx = vy = spin = turn = 0;
                return;
            }
            if (fallen > 0 || distance(px, py, x, y) > R * 1.45f) return;
            started = true;
            touches++;
            since = 0;
            best = record("toques", touches);
            vy = -600 - Math.min(160, touches * 4);
            vx = limit((x - px) * 5 + (RANDOM.nextFloat() - 0.5f) * 160, -380, 380);
            spin = vx * 1.6f;
            cry = pick("¡TOMA!", "¡OTRA!", "¡AY!", "¡MÁS!", "¡UY!", "¡ESO!", "¡ARRIBA!");
        }

        @Override void step(float dt) {
            since += dt;
            if (fallen > 0) {
                fallen += dt;
                return;
            }
            if (!started) {
                y = 190 + 8 * sin(t * 3);
                return;
            }
            vy += (1050 + Math.min(700, touches * 16)) * dt; // heavier and heavier
            x += vx * dt;
            y += vy * dt;
            turn += spin * dt;
            if (x < R && vx < 0 || x > w - R && vx > 0) {
                vx = -vx;
                spin = -spin;
            }
            if (y < 130 && vy < 0) vy = -vy * 0.3f; // lower than the way out
            if (y > GROUND) {
                y = GROUND;
                fallen = 0.01f;
            }
        }

        @Override void draw(Canvas c) {
            boolean down = fallen > 0;
            sky(c, 0xFF0B5A35, 0xFF2FAE6D);
            box(c, 0, 410, w, h + 10, 0, 0xFF0F6B38);
            for (int r = 0; r < 4; r++) for (int i = 0; i < 17; i++) {
                float wave = Math.max(0, sin(6.283 * (t * 0.6 - i / 16.0)));
                oval(c, 20 + i * 40 + r % 2 * 18, 255 + r * 34 - 22 * wave * wave * wave, 15, 15, alpha(CROWD[(i * 7 + r * 3) % 4], 0.35f + r * 0.1f));
            }
            box(c, 0, 386, w, 412, 0, 0xFF0A4A27);
            float high = part((GROUND - y) / 300);
            oval(c, x, 505, 88 - 40 * high, 14 - 6 * high, alpha(0, 0.45f - 0.25f * high));
            Cast.Pose p = pose();
            p.turn = down ? 0 : turn;
            float flat = since < 0.12f || fallen > 0 && fallen < 0.12f ? 0.84f : 1;
            p.wide = 2 - flat;
            p.tall = flat;
            p.look = down || touches > 2 ? Cast.Look.ANGRY : Cast.Look.OPEN;
            p.up = down ? 3 + 6 * Math.abs(sin(t * 17)) : since < 0.25f ? 5 : 0;
            p.tilt = down ? 9 * sin(t * 12) : 0;
            p.moveX = down ? 3 * sin(t * 70) : 0;
            cast.heat = down ? 1 : Math.min(1, touches / 25f);
            actor(c, x, y, SIZE, null);
            if (since < 0.4f && !down) words(c, cry, limit(x + 120, 110, w - 110), Math.max(60, y - 50), 34, 0xFFFFE14A);
            if (down) say(c, best && touches > 3 ? "¡¡" + touches + "!! ¡¡RÉCORD!!|¡¡Y ME DEJASTE CAER!!" : pick(1), 320, 210, 26, x, y - 80);
            else if (!started) words(c, "¡Tócalo para que no caiga!", w / 2, 360, 26, 0xFFFFFFFF);
            score(c, "" + touches, "TOQUES", records.best("toques"));
        }

        /** The same one all the time it is on the ground. */
        private String pick(int salt) {
            String[] all = {"¡¡PÉGAME BIEN!!", "¡¿ESO FUE TODO?!", "¡¡MI ABUELA PATEA MEJOR!!", "¡¡AL BANQUILLO!!", "¡¡FALTA!! ¡¡DEL PASTO!!"};
            return all[(touches + salt) % all.length];
        }
    }

    /** An old set with a knob: turn it. */
    static final class Dial extends Game {
        private static final String[] NAMES = {"NOTICIAS", "COCINA", "¡GOOOL!", "MÚSICA", "TERROR", "EL MAR"};
        private static final int N = NAMES.length;
        private static final float X = 530, Y = 330;

        int channel;
        private float angle, noise;
        private boolean turning;

        @Override void down(float x, float y) {
            turning = distance(x, y, X, Y) < 110;
            if (!turning) to((channel + 1) % N);
        }

        @Override void drag(float x, float y, float dx, float dy) {
            if (!turning) return;
            angle = (float) Math.toDegrees(Math.atan2(y - Y, x - X)) + 90;
            to(Math.floorMod(Math.round(angle * N / 360), N));
        }

        private void to(int next) {
            if (next == channel) return;
            channel = next;
            noise = 0.24f;
        }

        @Override void step(float dt) {
            noise = Math.max(0, noise - dt);
            if (touching && turning) return;
            float left = ((channel * 360f / N - angle) % 360 + 540) % 360 - 180;
            angle += left * Math.min(1, dt * 14);
        }

        @Override void draw(Canvas c) {
            boolean lost = noise > 0;
            sky(c, 0xFF7C1636, 0xFFEA4A72);
            if (channel == 4) cover(c, 0x05030A, 0.75f);
            if (channel == 5) cover(c, 0x0F6FB0, 0.75f);
            for (int i = 0; i < 4; i++) {
                float v = (t * 0.35f + i / 4f) % 1;
                line.setColor(alpha(0xFFFFFF, 0.32f * (1 - v)));
                line.setStrokeWidth(7 * (1 - v) + 1);
                c.drawCircle(285, 110, 40 + v * 380, line);
            }
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(18);
            c.drawLine(175, 460, 149, 506, line);
            c.drawLine(395, 460, 421, 506, line);
            Cast.Pose p = pose();
            if (lost) p.moveX = 7 * sin(t * 90);
            else switch (channel) {
                case 0: p.up = 2 * Math.abs(sin(t * 12)); break;
                case 1:
                    p.look = Cast.Look.HAPPY;
                    p.up = 2.5f * Math.abs(sin(t * 9));
                    p.turn += 4 * sin(t * 5);
                    break;
                case 2:
                    p.look = Cast.Look.OPEN;
                    p.up = 7 + 2 * sin(t * 22);
                    p.moveY = -10 * Math.abs(sin(t * 10));
                    break;
                case 3:
                    p.look = Cast.Look.SHUT;
                    p.turn += 9 * sin(t * 7);
                    break;
                case 4:
                    p.look = Cast.Look.BIG;
                    p.moveX = 3 * sin(t * 60);
                    p.tint = 0xB9C6E8;
                    p.tinted = 0.8f;
                    break;
                default:
                    p.look = Cast.Look.LIDS;
                    p.lids = 0.35f;
                    p.moveY = 12 * sin(t * 1.6);
                    p.turn += 5 * sin(t * 1.1);
                    p.tint = 0x9BD4FF;
                    p.tinted = 0.6f;
            }
            if (channel == 4 && !lost) piece(c, "fantasma", 110 + 30 * sin(t * 1.3), 330 + 20 * sin(t * 2), 6 * sin(t * 2), 1.5f, 0xFFFFFFFF, 0.55f + 0.35f * sin(t * 3));
            actor(c, 270, 300, 432, lost ? null : this::wear);
            if (lost) {
                for (int i = 0, k = (int) (t * 25); i < 170; i++)
                    box(c, any(i + k * 9) * w, any(i * 3 + k * 7) * h, any(i + k * 9) * w + 20 + 50 * any(i), any(i * 3 + k * 7) * h + 4, 0, i % 2 == 0 ? 0x8C000000 : 0x8CFFFFFF);
            } else scene(c);
            knob(c);
            score(c, "CH " + (channel + 1), NAMES[channel], 0);
        }

        private void wear(Canvas c) {
            if (channel == 0) put(c, "h_corbata", 0, -6, 0, 1);
            if (channel == 1) put(c, "h_chef", 0, 4, 0, 1);
            if (channel == 3) put(c, "h_audifonos", 0, 2, 0, 1);
        }

        private void scene(Canvas c) {
            switch (channel) {
                case 0:
                    box(c, 40, 482, 440, 526, 0, 0xFFFFFFFF);
                    box(c, 40, 482, 160, 526, 0, 0xFFD8262F);
                    words(c, "ÚLTIMA", 100, 513, 24, 0xFFFFFFFF);
                    c.save();
                    c.clipRect(166, 482, 440, 526);
                    String news = "alguien encontró el juego secreto · el control sigue perdido · mañana, más mañana · ";
                    words(c, news, 900 - (t * 90 + 420) % 1300, 512, 22, 0xFF1C1C22);
                    c.restore();
                    break;
                case 1:
                    for (int i = 0; i < 5; i++) {
                        float v = (t * 0.8f + i / 5f) % 1;
                        piece(c, i % 2 == 0 ? "cilantro" : "cebolla", 60 + i * 95, 520 - 900 * v * (1 - v), t * 200 + i * 60, 0.9f, 0xFFFFFFFF, 1);
                    }
                    break;
                case 2:
                    for (int i = 0; i < 26; i++)
                        piece(c, "confeti", any(i) * w, (any(i + 4) + t * 0.8f) % 1 * (h + 40) - 20, t * 200 + i * 40, 1.1f, new int[]{0xFFFFD95C, 0xFFFFFFFF, 0xFF8FF0B5, 0xFF80B4FF}[i % 4], 1);
                    break;
                case 3:
                    for (int i = 0; i < 5; i++) {
                        float v = (t * 0.7f + i / 5f) % 1;
                        words(c, i % 2 == 0 ? "♪" : "♫", 60 + i * 95, 440 - v * 300, 46, alpha(0xFFFFFF, 1 - v));
                    }
                    break;
                case 5:
                    for (int i = 0; i < 3; i++) piece(c, "pez", w + 60 - (t * (60 + 25 * i) + i * 260) % (w + 160), 180 + i * 130 + 10 * sin(t * 3 + i), 0, 0.8f + 0.2f * i, 0xFFFFFFFF, 1);
                    line.setStrokeWidth(4);
                    line.setColor(0xB3FFFFFF);
                    for (int i = 0; i < 9; i++) c.drawCircle(any(i) * w + 8 * sin(t * 3 + i), h - (any(i + 5) + t * 0.25f) % 1 * (h + 40), 6 + 9 * any(i + 2), line);
                    break;
                default:
            }
        }

        private void knob(Canvas c) {
            oval(c, X, Y, 60, 60, 0xFFFFFFFF);
            oval(c, X, Y, 46, 46, 0xFFC22A50);
            for (int i = 0; i < N; i++) {
                double a = Math.toRadians(i * 360.0 / N - 90);
                words(c, "" + (i + 1), X + 76 * cos(a), Y + 7 + 76 * sin(a), i == channel ? 28 : 20, i == channel ? 0xFFFFE14A : 0xFFFFFFFF);
            }
            double a = Math.toRadians(angle - 90);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(11);
            c.drawLine(X, Y, X + 38 * cos(a), Y + 38 * sin(a), line);
        }
    }

    /** Tito blows them; some have something inside. */
    static final class Bubbles extends Game {
        private static final String[] INSIDE = {"es|lunes", "nadie me|preguntó|a mí", "¿y si|no?", "mi ex|es feliz", "debo|renta", "sigo|aquí",
                "no hay|wifi", "¿para|qué?", "ya no|soy un|osezno", "hoy|tampoco", "era|broma…|¿o no?", "abrazo|no|incluido"};

        static final class Bubble { float x, y, vx, vy, r, age, popped; String inside = ""; }

        final List<Bubble> all = new ArrayList<>();
        int popped;
        private float next = 0.3f, sad;
        private String words = "";

        @Override void down(float x, float y) {
            for (int i = all.size() - 1; i >= 0; i--) {
                Bubble b = all.get(i);
                if (b.popped > 0 || distance(x, y, b.x, b.y) > radius(b) + 16) continue;
                b.popped = 0.01f;
                popped++;
                record("pompas", popped);
                if (!b.inside.isEmpty()) {
                    sad = 2.6f;
                    words = pick("…la explotaste.|Está bien.", "Ahí iba|mi esperanza.", "Gracias.|Pesaba mucho.", "Todo explota,|amiguito.");
                }
                return;
            }
        }

        private static float radius(Bubble b) { return b.r * Math.min(1, 0.25f + b.age * 1.4f); }

        @Override void step(float dt) {
            sad = Math.max(0, sad - dt);
            next -= dt;
            if (next <= 0 && sad <= 0 && all.size() < 14) {
                Bubble b = new Bubble();
                b.x = 374;
                b.y = 424;
                b.vx = -60 - RANDOM.nextFloat() * 130;
                b.vy = -70 - RANDOM.nextFloat() * 90;
                if (RANDOM.nextInt(4) == 0) b.inside = pick(INSIDE);
                b.r = b.inside.isEmpty() ? 28 + RANDOM.nextFloat() * 28 : 66;
                all.add(b);
                next = 0.45f + RANDOM.nextFloat() * 0.7f;
            }
            for (Iterator<Bubble> it = all.iterator(); it.hasNext(); ) {
                Bubble b = it.next();
                b.age += dt;
                if (b.popped > 0) {
                    b.popped += dt;
                    if (b.popped > 0.45f) it.remove();
                    continue;
                }
                b.vx += (b.x < b.r ? 60 : 0) * dt;
                b.vx *= 1 - 0.35f * dt;
                b.vy += (-26 - b.vy) * 0.5f * dt;
                b.x += (b.vx + 12 * sin(t * 2 + b.r)) * dt;
                b.y += b.vy * dt;
                if (b.y < -b.r) it.remove();
            }
        }

        @Override void draw(Canvas c) {
            boolean down = sad > 0, blows = !down && next < 0.3f;
            sky(c, 0xFFB87C00, 0xFFF0B928);
            for (int i = 0; i < 7; i++) {
                float v = (any(i) + t * 0.012f) % 1;
                piece(c, "nube", v * (w + 200) - 100, 60 + 330 * any(i + 6), 0, 0.8f + any(i + 2), 0xFFFFFFFF, 0.16f);
            }
            Cast.Pose p = pose();
            p.turn += down ? 0 : 4 * sin(t * 4);
            p.up = blows ? 1.8f : down ? 1.4f * Math.max(0, sin(t * 6)) : 0;
            p.look = down ? Cast.Look.SAD : Cast.Look.HAPPY;
            actor(c, 485, 400, 365, null);
            line.setColor(0xFFFF7A90);
            line.setStrokeWidth(11);
            c.drawLine(345, 500, 365, 455, line);
            oval(c, 374, 434, 24, 24, 0x66BFEAFF);
            line.setStrokeWidth(9);
            c.drawCircle(374, 434, 24, line);
            for (Bubble b : all) {
                float r = radius(b);
                if (b.popped > 0) {
                    float v = b.popped / 0.45f;
                    line.setColor(alpha(0xFFFFFF, 1 - v));
                    line.setStrokeWidth(5);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        float d = r * (0.8f + 0.6f * v);
                        c.drawLine(b.x + d * cos(a), b.y + d * sin(a), b.x + (d + 16) * cos(a), b.y + (d + 16) * sin(a), line);
                    }
                    words(c, "¡pop!", b.x, b.y + 8, 26, alpha(0xFFFFFF, 1.5f - v));
                    continue;
                }
                oval(c, b.x, b.y, r, r, 0x59D9F4FF);
                line.setColor(0xFFFFFFFF);
                line.setStrokeWidth(3);
                c.drawCircle(b.x, b.y, r, line);
                line.setStrokeWidth(5);
                c.drawArc(b.x - r * 0.72f, b.y - r * 0.72f, b.x + r * 0.72f, b.y + r * 0.72f, 195, 50, false, line);
                if (b.inside.isEmpty()) continue;
                String[] rows = b.inside.split("\\|");
                float z = 19 * r / b.r;
                for (int i = 0; i < rows.length; i++) words(c, rows[i], b.x, b.y + 7 + (i - (rows.length - 1) / 2f) * z * 1.15f, z, 0xFF5C4300);
            }
            if (down) say(c, words, 170, 440, 22, 370, 430);
            score(c, "" + popped, "POMPAS", records.best("pompas"));
        }
    }

    /** Just one more chapter: touch him when his eyes close, and only then. */
    static final class Sofa extends Game {
        private static final float CHAPTER_S = 5;

        int chapters;
        float sleep; // from 0, awake, to 1
        boolean out;
        private float chapter, startled, cross, outFor;
        private boolean best;
        private String words = "";

        @Override void down(float x, float y) {
            if (out) {
                if (outFor < 0.8f) return;
                out = false;
                chapters = 0;
                chapter = sleep = outFor = 0;
                startle();
                return;
            }
            if (distance(x, y, 330, 300) > 210) return;
            if (sleep < 0.4f) { // he was watching
                sleep += 0.12f;
                cross = 1.2f;
                words = pick("¡Shh! ¡Déjame ver!", "¡Estoy despierto!", "¡Me tapas la tele!");
            } else {
                sleep = 0;
                startle();
            }
        }

        private void startle() {
            startled = 0.7f;
            cross = 0;
            words = pick("¡¿QUÉ PASÓ?!", "¡NO DORMÍA!", "¡¿QUIÉN MURIÓ?!", "¡YA LA VI!", "¡¿ES EL FINAL?!", "¡PONLE SIGUIENTE!");
        }

        @Override void step(float dt) {
            startled = Math.max(0, startled - dt);
            cross = Math.max(0, cross - dt);
            if (out) {
                outFor += dt;
                return;
            }
            chapter += dt / CHAPTER_S;
            if (chapter >= 1) {
                chapter = 0;
                chapters++;
                best = record("capitulos", chapters);
            }
            if (startled <= 0) sleep += dt * (0.26f + 0.045f * chapters) * (0.7f + 0.6f * any((int) (t * 2)));
            if (sleep >= 1) out = true;
        }

        @Override void draw(Canvas c) {
            boolean wakes = startled > 0;
            sky(c, 0xFF160D33, 0xFF3D2380);
            cover(c, 0x9FD0FF, 0.08f + 0.05f * sin(t * 13) + 0.03f * sin(t * 31));
            box(c, 44, 160, 174, 280, 8, 0xFF0B0720);
            line.setColor(0xFF6B4BC0);
            line.setStrokeWidth(6);
            c.drawRoundRect(44, 160, 174, 280, 8, 8, line);
            c.drawLine(109, 162, 109, 278, line);
            c.drawLine(46, 220, 172, 220, line);
            oval(c, 140, 192, 13, 13, 0xFFFFE9C9);
            box(c, 110, 300, 550, 490, 46, 0xFF6A3FD0);
            box(c, 70, 350, 154, 500, 36, 0xFF7D52E6);
            box(c, 506, 350, 590, 500, 36, 0xFF7D52E6);
            Cast.Pose p = pose();
            if (wakes) {
                p.look = Cast.Look.OPEN;
                p.moveY = -30 * startled / 0.7f;
                p.up = 6;
                p.tilt = -9;
            } else {
                p.look = out ? Cast.Look.SHUT : Cast.Look.LIDS;
                p.lids = 0.2f + 0.7f * sleep;
                p.turn += out ? 16 : 11 * sleep;
                p.moveY = 16 * sleep;
                p.up = cross > 0 ? 3 * Math.abs(sin(t * 20)) : 0;
            }
            actor(c, 330, 295, 307, null);
            float breath = 6 * sin(t * 2.4);
            path.rewind();
            path.moveTo(140, h + 10);
            path.lineTo(140, 420 - breath);
            path.quadTo(200, 372 - breath, 330, 384 - breath);
            path.quadTo(460, 396 - breath, 520, 420 - breath);
            path.lineTo(520, h + 10);
            fill.setColor(0xFFFFB052);
            c.drawPath(path, fill);
            for (int i = 0; i < 5; i++) box(c, 172 + i * 76, 404 - breath + Math.abs(i - 2) * 7, 185 + i * 76, h + 10, 0, 0xFFFF8A3C);
            if (out || !wakes && sleep > 0.75f) for (int i = 0; i < 3; i++) {
                float v = (t * 0.8f + i / 3f) % 1;
                words(c, "z", 440 + v * 50 + i * 8, 250 - v * 110, 26 + v * 30, alpha(0xFFFFFF, 1 - v));
            }
            if (out) {
                say(c, chapters + (chapters == 1 ? " capítulo." : " capítulos.") + (best && chapters > 0 ? "|¡Nuevo récord!" : "|zzz…"), 360, 120, 25, 350, 215);
                if (outFor > 1.2f) words(c, "Tócalo para otra maratón", w / 2, 525, 22, 0xFFFFFFFF);
            } else if (wakes || cross > 0) say(c, words, 360, 130, 23, 345, 215);
            // How much is left of this one.
            box(c, 212, 40, 480, 50, 5, 0x55FFFFFF);
            box(c, 212, 40, 212 + 268 * chapter, 50, 5, 0xFFFFD95C);
            score(c, "" + chapters, "CAPÍTULOS", records.best("capitulos"));
        }
    }

    /** They eat what nobody has read. */
    static final class Worms extends Game {
        private static final int[] COLORS = {0xFFFF8A6B, 0xFFFFD25E, 0xFF7FD6A5, 0xFFFFB3D1, 0xFFA9C8FF, 0xFFFF6B7E, 0xFFC9A4FF, 0xFFFFF0CF};
        private static final int[] SHELVES = {225, 375, 525};
        private static final int LIVES = 5;

        static final class Worm { float x, y, age, stays, caught; boolean ate; }

        final List<Worm> all = new ArrayList<>();
        int caught, eaten;
        private float next = 0.8f, gaze, shush, over;

        @Override void down(float x, float y) {
            if (over > 0) {
                if (over < 0.8f) return;
                over = caught = eaten = 0;
                next = 0.5f;
                all.clear();
                return;
            }
            for (Worm m : all) {
                if (m.caught > 0 || m.ate || distance(x, y, m.x, m.y) > 58) continue;
                m.caught = 0.01f;
                caught++;
                record("gusanitos", caught);
                return;
            }
            if (x > 400 && y > 260) shush = 1;
        }

        @Override void step(float dt) {
            shush = Math.max(0, shush - dt);
            if (over > 0) {
                over += dt;
                return;
            }
            next -= dt;
            float pace = 1 / (1 + caught * 0.035f);
            if (next <= 0) {
                Worm m = new Worm();
                int shelf = RANDOM.nextInt(3);
                m.x = shelf == 0 ? 240 + RANDOM.nextFloat() * 290 : 45 + RANDOM.nextFloat() * 310;
                m.y = SHELVES[shelf] - 112;
                m.stays = 0.55f + 1.25f * pace;
                boolean near = false;
                for (Worm o : all) near |= distance(o.x, o.y, m.x, m.y) < 90;
                if (!near) all.add(m);
                next = near ? 0.1f : (0.5f + 0.8f * RANDOM.nextFloat()) * pace + 0.15f;
            }
            float look = 0;
            for (Iterator<Worm> it = all.iterator(); it.hasNext(); ) {
                Worm m = it.next();
                m.age += dt;
                look = limit((m.x - 505) / 200, -1, 1);
                if (m.caught > 0) {
                    if ((m.caught += dt) > 0.4f) it.remove();
                } else if (!m.ate && m.age > m.stays) {
                    m.ate = true;
                    if (++eaten >= LIVES) over = 0.01f;
                } else if (m.age > m.stays + 0.7f) it.remove();
            }
            gaze += (look - gaze) * Math.min(1, dt * 8);
        }

        @Override void draw(Canvas c) {
            sky(c, 0xFF132C5C, 0xFF2558AB);
            for (int r = 0; r < 3; r++) {
                float y = SHELVES[r], x = 18, end = r == 0 ? w - 20 : 395;
                for (int i = 0; x < end; i++) {
                    float wide = 24 + 20 * any(i + r * 40), tall = 82 + 34 * any(i + r * 17);
                    box(c, x, y - tall, x + wide - 3, y, 4, COLORS[(i * 3 + r * 5) % 8]);
                    box(c, x + 4, y - tall + 13, x + wide - 7, y - tall + 18, 0, 0x33000000);
                    box(c, x + 4, y - 22, x + wide - 7, y - 17, 0, 0x33000000);
                    x += wide;
                }
                box(c, 0, y, w, y + 15, 0, 0xFF0C1F42);
            }
            for (Worm m : all) worm(c, m);
            Cast.Pose p = pose();
            p.turn = 2 + 2 * sin(t * 1.1);
            p.gazeX = gaze == 0 ? 0.01f : gaze;
            boolean talks = shush > 0 || over > 0 && over < 2;
            p.up = talks ? 3 * Math.abs(sin(t * 9)) : 0;
            actor(c, 505, 405, 346, null);
            if (over > 0) {
                say(c, "Se comieron " + LIVES + " libros.|" + (caught == 0 ? "Ni los leyó, ni los cuidó." : caught < 15 ? "Esperaba más de usted." : "No estuvo mal. Lo anoto."), 215, 300, 21, 430, 370);
                if (over > 1.2f) words(c, "Toca para volver a cuidar los libros", 215, 470, 20, 0xFFFFFFFF);
            } else if (shush > 0) say(c, "Shhh.", 400, 270, 28, 450, 340);
            score(c, "" + caught, "GUSANITOS", records.best("gusanitos"));
            for (int i = 0; i < LIVES; i++) box(c, 214 + i * 26, 40, 232 + i * 26, 66, 4, i < LIVES - eaten ? 0xFFFFD25E : 0x44FFFFFF);
        }

        private void worm(Canvas c, Worm m) {
            float in = part(Math.min(m.age / 0.18f, (m.stays + 0.7f - m.age) / 0.2f)), gone = m.caught / 0.4f;
            c.save();
            c.translate(m.x, m.y + 46 * (1 - in));
            c.scale(1 + gone, 1 + gone);
            float a = in * (1 - gone);
            for (int i = 3; i >= 0; i--) oval(c, 6 * sin(t * 9 + i), i * 17 - 14, 17 - i * 1.5f, 17 - i * 1.5f, alpha(i % 2 == 1 ? 0x8EE05A : 0xB6F07A, a));
            float x = 6 * sin(t * 9);
            for (int s = -1; s < 2; s += 2) {
                oval(c, x + 6 * s, -19, 5, 5, alpha(0xFFFFFF, a));
                oval(c, x + 6 * s + 1, -19, 2.5f, 2.5f, alpha(0, a));
            }
            path.rewind();
            path.moveTo(x - 5, -10);
            path.rQuadTo(5, 6, 11, 0);
            line.setColor(alpha(0x2C5A12, a));
            line.setStrokeWidth(2.5f);
            c.drawPath(path, line);
            c.restore();
            if (m.caught > 0) words(c, "¡Te tengo!", limit(m.x, 80, w - 80), m.y - 30 - 30 * gone, 24, 0xFFFFE14A);
            else if (m.ate) words(c, "ñam ñam", limit(m.x, 80, w - 80), m.y - 38, 22, 0xFFE9FFD2);
        }
    }
}
