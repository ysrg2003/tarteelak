# تراخيص التبعيات والمصادر

هذا الفهرس سجل المستودع. البيان المعتمد والذي يطابق البناء هو `app/src/main/assets/third_party_licenses/CREDITS.md` (يُشحن داخل APK ويُعرض في شاشة «الحقوق وإشعارات المصادر»)، ونسخته العامة على https://tarteelak-site.vercel.app/licences.html . حُدّث هذا الملف في 6 ديسمبر 2026 ليطابق الإصدار المنشور 1.0.12.

| المكوّن | الترخيص/الحالة | المصدر الرسمي |
|---|---|---|
| شيفرة التطبيق | MIT | `LICENSE` |
| quran-align code | MIT (لا كود منه في التطبيق) | https://github.com/cpfair/quran-align/blob/master/LICENSE |
| quran-align timing data | CC BY 4.0، مع ربط المقاطع بكلمات التطبيق وتسوية ست آيات: 2:181، 8:6، 13:37، 15:7، 27:20، 36:22 | https://creativecommons.org/licenses/by/4.0/ |
| بيانات القرآن والتلاوات والتفسير | شروط مطوّري Quran Foundation؛ التطبيق لا يستضيف الصوت ولا يعيد توزيعه | https://api-docs.quran.foundation/legal/developer-terms/ |
| توقيتات الحصري | مقاطع Quran Foundation للتلاوة 6، تُقرأ عند التشغيل؛ لا ملف توقيت مضمَّن | https://api.quran.com |
| QUL / Tarteel timing data | غير مضمَّنة. ملف مبني من QUL أُزيل في النسخة 19 بقرار صاحب التطبيق في 5 ديسمبر 2026 | https://qul.tarteel.ai/ |
| Sherpa-ONNX/ONNX Runtime/FastConformer | مستبعدة؛ لا تدخل Gradle أو source sets أو APK، وكل إشارة إليها تاريخية | — |
| ملفات الصوت | لا ملفات صوت في المستودع؛ `app/src/offline/assets/quran/audio/` فيه ملفا manifest فقط | — |
| Tanzil metadata | CC BY 3.0، والملف يُستخدم كما هو دون تغيير | https://tanzil.net/download |
| AndroidX/Kotlin/Compose | Apache 2.0 | https://www.apache.org/licenses/LICENSE-2.0 |
| JUnit 4.13.2 | EPL 1.0، للاختبار فقط ولا يدخل APK | https://www.eclipse.org/legal/epl-v10.html |
| خط KFGQPC ونص المصحف | لا موافقة مكتوبة من المجمع؛ يُعتمد على نص الرخصة داخل ملف الخط وعلى أن التطبيق مجاني ولا يُباع | https://fonts.qurancomplex.gov.sa/ |
| quran.com-images | الكود GPL بحسب README، والخطوط والصفحات لمجمع الملك فهد؛ مرجع تحقق خارجي فقط ولا يُشحن | https://github.com/quran/quran.com-images |
| Quran-PNG | لا LICENSE ظاهر؛ مرجع تحقق فقط ولا يُشحن | https://github.com/GovarJabbar/Quran-PNG |

## ملاحظات

MIT وApache يتطلبان إبقاء إشعارات الحقوق ونصوص التراخيص وفق شروطهما. CC BY يتطلب الإسناد ورابط الترخيص وبيان التغييرات. هذا الفهرس لا يمنح أي حق للأصول التي لم يظهر ترخيصها أو إذنها الخاص، ولا يحل محل مراجعة صاحب الحق. التفاصيل الكاملة في `app/src/main/assets/third_party_licenses/CREDITS.md`، وسجلات البحث التاريخية في `docs/LEGAL_*.md`.
