package com.bilinmeyennumara.engine.model

import com.bilinmeyennumara.engine.Engine

/** Testlerde kullanılan örnek bölümler. */
object SampleEpisodes {
    /** Her düğüm, ek, etki, koşul ve bekleme türünü en az bir kez içerir. */
    val everyNodeType =
        CompiledEpisode(
            formatVersion = Engine.STORY_FORMAT_VERSION,
            storyId = "ornek",
            season = 1,
            episode = 1,
            title = "Örnek bölüm",
            characters = listOf(CharacterDef("Deniz", owner = true), CharacterDef("Ayla", asciiOnly = true)),
            features = Features(battery = BatteryFeature(start = 23)),
            nodes =
            listOf(
                Node.Scene(line = 12, imageId = "yayla_evi_gece", musicId = "ruzgar_1", ambienceId = "firtina"),
                Node.Message(line = 13, speaker = "Deniz", text = "Bu mesajı alan biri varsa cevap versin."),
                Node.BatteryChange(line = 15, delta = -1),
                Node.ChoiceGroup(
                    line = 17,
                    id = "giris#1",
                    timeout = Timeout(seconds = 7200, target = "kimsin"),
                    options =
                    listOf(
                        ChoiceOption(text = "Buradayım.", target = "kimsin", effects = listOf(Effect.TrustDelta(1))),
                        ChoiceOption(
                            text = "Şaka mı bu?",
                            target = "kimsin",
                            effects = listOf(Effect.TrustDelta(-1), Effect.SetFlag("supheci", true)),
                        ),
                        ChoiceOption(
                            text = "Kamerayı aç.",
                            target = "kimsin",
                            condition = Condition.Flag("izi_buldu"),
                        ),
                    ),
                ),
                // 4: "kimsin"
                Node.Message(
                    line = 34,
                    speaker = "Deniz",
                    text = "Kapının önünde bu izleri buldum.",
                    attachment = Attachment.Photo("kapi_onu"),
                ),
                Node.Evidence(line = 35, photoId = "kapi_onu", regionId = "nalcali_iz", target = "son"),
                Node.Message(
                    line = 45,
                    speaker = "Deniz",
                    text = "Dışarıda bir motor sesi var.",
                    attachment = Attachment.Voice("deniz_ornek_01"),
                ),
                Node.VisualEffect(line = 44, effect = EffectKind.VIBRATION),
                Node.Pause(line = 46, seconds = 3),
                Node.PhoneMoment(line = 47, roomId = "yayla_evi_karanlik"),
                Node.Sound(line = 49, soundId = "kapi_gicirti"),
                Node.Branch(
                    line = 51,
                    condition =
                    Condition.Or(
                        listOf(
                            Condition.Flag("supheci", negated = true),
                            Condition.And(
                                listOf(
                                    Condition.Compare(Subject.TRUST, Operator.LE, 3),
                                    Condition.Compare(Subject.BATTERY, Operator.LT, 10),
                                ),
                            ),
                        ),
                    ),
                    target = "son",
                ),
                Node.Music(line = 70, musicId = null),
                Node.Wait(line = 72, duration = WaitDuration.Relative(seconds = 300), notification = "Deniz 5 dakika sonra yazacak"),
                Node.Wait(line = 82, duration = WaitDuration.ClockTime(hour = 8, minute = 0), notification = "Deniz yazdı"),
                Node.Message(line = 74, speaker = "Sen", text = "İyi misin?"),
                Node.SetFlag(line = 90, name = "supheci", value = false),
                Node.TrustChange(line = 41, delta = 1),
                Node.GalleryChange(line = 89, itemId = "kayip_haberi", stateId = "liste_cumlesi"),
                Node.Goto(line = 52, target = "son"),
                // 20: "son"
                Node.Message(line = 88, speaker = "Ayla", text = "bu numara kimin? abim mi yaziyor?"),
                Node.Branch(line = 60, condition = Condition.PreviousEnding("c"), target = "final"),
                Node.EndEpisode(line = 91),
                // 23: "final"
                Node.EndSeason(line = 95, endingId = "a"),
            ),
            labels = mapOf("giris" to 0, "kimsin" to 4, "son" to 20, "final" to 23),
        )

    /** Biçimi sabit tutulan küçük bölüm ve onun beklenen JSON'u (şema değişirse bu test kırılır). */
    val small =
        CompiledEpisode(
            formatVersion = 4,
            storyId = "ornek",
            season = 1,
            episode = 1,
            title = "Örnek",
            characters = listOf(CharacterDef("Deniz", owner = true)),
            nodes =
            listOf(
                Node.Scene(line = 1, imageId = "ev"),
                Node.Message(line = 2, speaker = "Deniz", text = "Merhaba"),
                Node.ChoiceGroup(
                    line = 3,
                    id = "giris#1",
                    options =
                    listOf(
                        ChoiceOption(text = "Evet", target = "a", effects = listOf(Effect.TrustDelta(1))),
                        ChoiceOption(text = "Hayır", target = "a", condition = Condition.Flag("x", negated = true)),
                    ),
                ),
                Node.EndEpisode(line = 5),
            ),
            labels = mapOf("giris" to 0, "a" to 3),
        )

    const val SMALL_JSON =
        """{"formatVersion":4,"storyId":"ornek","season":1,"episode":1,"title":"Örnek",""" +
            """"characters":[{"name":"Deniz","owner":true}],""" +
            """"nodes":[{"type":"scene","line":1,"imageId":"ev"},""" +
            """{"type":"message","line":2,"speaker":"Deniz","text":"Merhaba"},""" +
            """{"type":"choice","line":3,"id":"giris#1","options":[""" +
            """{"text":"Evet","target":"a","effects":[{"type":"trust","delta":1}]},""" +
            """{"text":"Hayır","target":"a","condition":{"type":"flag","name":"x","negated":true}}]},""" +
            """{"type":"endEpisode","line":5}],""" +
            """"labels":{"giris":0,"a":3}}"""
}
