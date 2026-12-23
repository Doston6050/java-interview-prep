# Dars tushuntirishlari

Har bir fayl bitta lessonning tushuntirishi. Ilova ishga tushganda `LessonContentImporter` ularni bazaga yuklaydi.
Fayl o'zgarsa, keyingi ishga tushishda yangilanadi. Admin saytda tahrirlagan lesson fayldan yangilanmaydi,
uni admin sahifasidagi "Fayldan qayta yuklash" tugmasi bilan majburan yangilash mumkin.

Joylashuv: `lessons/<modul raqami>/<lesson raqami>.md`, masalan `lessons/01/03.md`.

## Format

```
---
module: 1
lesson: 3
title: Operators
---

## Sarlavha
Oddiy matn bloki. Ro'yxat uchun "- " ishlatiladi, `kod` va **qalin** yozuv mumkin.

```java Kod sarlavhasi
int a = 1;
```
> Kod ostidagi izoh

:::animation Animatsiya sarlavhasi
> Animatsiyaning umumiy izohi
step: 1-qadam izohi
box stack "Stack" 5 5 30 50 primary
circle obj "new User()" 60 20 18 12 accent
label note "matn" 40 52 30 6 muted
arrow ref stack obj "reference" accent
step: 2-qadam izohi
...
:::
```

Animatsiya maydoni 100 x 60. `box`, `circle`, `label`: id, "yozuv", x, y, w, h, rang.
`arrow`: id, qayerdan, qayerga, "yozuv", rang. Ranglar: primary, accent, muted, success, danger, warning.
Har bir step o'sha paytda ekranda turgan barcha elementlarni to'liq sanaydi.
