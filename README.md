# AR Qal’a Hujumi

Angry Birds AR va Pokémon GO uslubidagi kengaytirilgan reallik (AR) o‘yini.
**Bajardi:** Komilbekov Abdulloh · Fan: Virtual va kengaytirilgan reallik (VR/AR), 2-amaliy topshiriq

## O‘yin
Telefon kamerasi pol yoki stolni aniqlaydi, o‘yinchi tekislikka tegib qal’a (o‘yin maydoni) qo‘yadi.
Ekranga tegilganda to‘p kameradan o‘sha tomonga uchadi. Maqsad — barcha maxluqlarni yo‘q qilish.

## Imkoniyatlar
- Kamera va gorizontal sirtlarni aniqlash (ARCore), maydonni joylashtirish
- Bosh menyu, daraja tanlash, sozlamalar, qoidalar, natijalar jadvali
- 3 ta daraja (murakkabligi ortib boradi), boss va harakatlanuvchi maxluqlar
- 7 xil 3D-obyekt: to‘p, maxluq, boss, yog‘och quti, tosh devor, TNT bochka, yulduz (+ portlash, platforma)
- Ball, vaqt va urinishlar (to‘plar) hisobi, yulduzli baholash
- Fizika: to‘qnashuvlar, qulash, portlash zanjiri; animatsiya va ovoz effektlari, tebranish
- Pauza, qayta boshlash, natijani skrinshot qilib galereyaga saqlash

## Texnologiyalar
Kotlin · Jetpack Compose · Google ARCore · SceneView (Filament) · glTF/GLB modellar va ovozlar (Python: trimesh, numpy) · SoundPool

## Talablar
ARCore'ni qo‘llab-quvvatlaydigan Android telefon (Android 7.0+), "Google Play Services for AR". Emulatorda AR ishlamaydi.
