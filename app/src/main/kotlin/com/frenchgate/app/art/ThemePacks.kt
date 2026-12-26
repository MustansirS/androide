package com.frenchgate.app.art

import com.frenchgate.core.CognateKind
import com.frenchgate.core.Section

sealed interface Scene {
    class Castle(val colors: CastleColors) : Scene
    data object City : Scene
    data object Temple : Scene
    data object Monolith : Scene
    data object Passage : Scene
    data object NailedGate : Scene

    /** Standing still. `openness` 0 is a lowered gate, 1 a raised one. */
    fun draw(context: Art, size: Extent, openness: Double) = when (this) {
        is Castle -> CastleArt.draw(context, size, openness, colors)
        City -> CityArt.draw(context, size, openness)
        Temple -> TempleArt.draw(context, size, openness)
        Monolith -> MonolithArt.draw(context, size, openness)
        Passage -> PassageArt.draw(context, size, openness)
        NailedGate -> NailedGateArt.draw(context, size, openness)
    }
}

class Host(val character: CastMember, val french: String, val english: String)

/** The part of a theme that only the app needs: its home scene, its cast and what they say. */
class ThemePack(
    val scene: Scene,
    /** Stands at the gate while the apps are locked. */
    val guardian: CastMember,
    val castColors: CastColors,
    /** The part of the manifest with its app icon. */
    val icon: String,
    /** Any section left out borrows its host from the storybook. */
    private val hosts: Map<Section, Host> = emptyMap(),
    /** Who brings cognates, and who brings false friends. */
    private val good: CastMember = CastMember.FAIRY, private val evil: CastMember = CastMember.VAMPIRE,
) {
    fun host(kind: CognateKind) = if (kind == CognateKind.COGNATE) good else evil

    /** The two share Cognates and faux amis, unless they are two sides of its one host. */
    val cognateHosts: List<CastMember>
        get() {
            val host = host(Section.COGNATES).character
            return if (host == evil) listOf(good, evil) else listOf(host)
        }

    fun host(section: Section) = hosts[section] ?: storybook.getValue(section)

    companion object {
        val current get() = named(Theme.look.id)

        fun named(id: ThemeID) = when (id) {
            ThemeID.MEDIEVAL -> medieval
            ThemeID.CYBERPUNK -> cyberpunk
            ThemeID.OLYMPUS -> olympus
            ThemeID.ECLIPSE -> eclipse
            ThemeID.TRANSHUMANS -> transhumans
            ThemeID.CAT_KING -> catKing
        }

        private val storybook = mapOf(
            Section.VOCABULARY to Host(CastMember.WIZARD, "Chaque mot est un sort.", "Every word is a spell."),
            Section.VERBS to Host(CastMember.KNIGHT, "En avant !", "Forward!"),
            Section.NOUNS to Host(CastMember.QUEEN, "Le ou la ? Choisis bien.", "Le or la? Choose well."),
            Section.PREPOSITIONS to Host(CastMember.GHOST, "Je passe à travers les murs.", "I pass through walls."),
            Section.ADVERBS to Host(CastMember.WEREWOLF, "Je cours vite, surtout la nuit.", "I run fast, especially at night."),
            Section.COGNATES to Host(CastMember.VAMPIRE, "Ami ou faux ami ? Méfie-toi.", "Friend or false friend? Beware."),
            Section.GRAMMAR to Host(CastMember.WITCH, "Une bonne phrase, c'est une recette.", "A good sentence is a recipe."),
            Section.SENTENCES to Host(CastMember.BARD, "Écoute bien mon histoire.", "Listen well to my story."),
            Section.MIXED to Host(CastMember.MASCOT, "Un peu de tout, s'il te plaît !", "A bit of everything, please!"),
        )

        private val medieval = ThemePack(Scene.Castle(Palettes.moonlit), CastMember.KNIGHT, Palettes.storybook, "IconMedieval")

        private val cyberpunk = ThemePack(Scene.City, CastMember.ROBOT, Palettes.neon, "IconCyberpunk", mapOf(
            Section.VOCABULARY to Host(CastMember.HACKER, "Un mot de passe de plus.", "One more password."),
            Section.VERBS to Host(CastMember.ROBOT, "Systèmes en marche !", "Systems running!"),
            Section.NOUNS to Host(CastMember.IDOL, "Le ou la ? Le public attend.", "Le or la? The audience is waiting."),
            Section.PREPOSITIONS to Host(CastMember.DRONE, "Dessus, dessous, partout !", "Above, below, everywhere!"),
            Section.ADVERBS to Host(CastMember.BIKER, "Je roule vite, surtout la nuit.", "I ride fast, especially at night."),
            Section.COGNATES to Host(CastMember.ANDROID, "J'ai l'air humain. Méfie-toi.", "I look human. Beware."),
            Section.GRAMMAR to Host(CastMember.ENGINEER, "Une phrase, c'est du code.", "A sentence is code."),
            Section.SENTENCES to Host(CastMember.DJ, "Monte le son !", "Turn up the volume!"),
            Section.MIXED to Host(CastMember.MASCOT, "Je suis un chat-bot. Miaou !", "I'm a chatbot (“chat” means cat). Meow!"),
        ), CastMember.ANDROID_HUMAN, CastMember.ANDROID_MACHINE)

        private val olympus = ThemePack(Scene.Temple, CastMember.ARES, Palettes.storybook, "IconOlympus", mapOf(
            Section.VOCABULARY to Host(CastMember.SOCRATES, "Je sais que je ne sais rien.", "I know that I know nothing."),
            Section.VERBS to Host(CastMember.HERCULES, "Encore un travail ? Facile !", "Another labour? Easy!"),
            Section.NOUNS to Host(CastMember.APHRODITE, "Le ou la ? Écoute ton cœur.", "Le or la? Listen to your heart."),
            Section.PREPOSITIONS to Host(CastMember.POSEIDON, "Sur la mer, sous la mer, partout !", "On the sea, under the sea, everywhere!"),
            Section.ADVERBS to Host(CastMember.HERMES, "Je vole vite, très vite !", "I fly fast, very fast!"),
            Section.COGNATES to Host(CastMember.MEDUSA, "Héros ou monstre ? Ouvre l'œil !", "Hero or monster? Keep your eyes open!"),
            Section.GRAMMAR to Host(CastMember.HEPHAESTUS, "Une bonne phrase, ça se forge.", "A good sentence has to be forged."),
            Section.SENTENCES to Host(CastMember.APOLLO, "Chaque phrase est une chanson.", "Every sentence is a song."),
            Section.MIXED to Host(CastMember.MASCOT, "Un peu de tout, au galop !", "A bit of everything, at a gallop!"),
        ), CastMember.PERSEUS, CastMember.MEDUSA)

        private val eclipse = ThemePack(Scene.Monolith, CastMember.SENTINEL, Palettes.storybook, "IconEclipse", mapOf(
            Section.VOCABULARY to Host(CastMember.ARCHIVIST, "Chaque mot devient une étoile.", "Every word becomes a star."),
            Section.VERBS to Host(CastMember.SENTINEL, "Avance. La pierre se souvient.", "Move forward. Stone remembers."),
            Section.NOUNS to Host(CastMember.SOVEREIGN, "Le soleil, la lune. Choisis.", "The sun, the moon. Choose."),
            Section.PREPOSITIONS to Host(CastMember.DRIFTER, "Dans l'eau, sous l'eau, sans fin.", "In the water, under the water, without end."),
            Section.ADVERBS to Host(CastMember.RUNNER, "Je ne m'arrête jamais.", "I never stop."),
            Section.COGNATES to Host(CastMember.MIMIC, "Un visage dit vrai. L'autre ment.", "One face tells the truth. The other lies."),
            Section.GRAMMAR to Host(CastMember.ARCHITECT, "Tout a une structure.", "Everything has a structure."),
            Section.SENTENCES to Host(CastMember.VOICE, "Écoute. Je ne suis que du son.", "Listen. I am nothing but sound."),
            Section.MIXED to Host(CastMember.MASCOT, "De tous les mondes à la fois.", "From every world at once."),
        ), CastMember.MIMIC_TRUE, CastMember.MIMIC_FALSE)

        private val transhumans = ThemePack(Scene.Passage, CastMember.LOOKOUT, Palettes.storybook, "IconTranshumans", mapOf(
            Section.VOCABULARY to Host(CastMember.READER, "Un livre de plus, mille mots de plus.", "One more book, a thousand more words."),
            Section.VERBS to Host(CastMember.COURIER, "Toujours en mouvement !", "Always on the move!"),
            Section.NOUNS to Host(CastMember.SHOPPER, "Le pain, la pomme, les poireaux.", "The bread, the apple, the leeks."),
            Section.PREPOSITIONS to Host(CastMember.GARDENER, "Derrière les feuilles, devant toi.", "Behind the leaves, in front of you."),
            Section.ADVERBS to Host(CastMember.SPRINTER, "Vite, encore plus vite !", "Fast, even faster!"),
            Section.COGNATES to Host(CastMember.MASKED, "Un ami ? Regarde sous le masque.", "A friend? Look under the mask."),
            Section.GRAMMAR to Host(CastMember.TINKERERS, "On démonte la phrase, puis on la remonte.", "We take the sentence apart, then put it back together."),
            Section.SENTENCES to Host(CastMember.CALLER, "Allô ? Raconte-moi tout.", "Hello? Tell me everything."),
            Section.MIXED to Host(CastMember.MASCOT, "Un peu de tout, sans atterrir !", "A bit of everything, without landing!"),
        ), CastMember.FRIEND, CastMember.MASKED)

        private val catKing = ThemePack(Scene.NailedGate, CastMember.NAIL_LORD, Palettes.storybook, "IconCatKing", mapOf(
            Section.VOCABULARY to Host(CastMember.ASTRONOMER, "Chaque mot est une planète.", "Every word is a planet."),
            Section.VERBS to Host(CastMember.ROOK, "Au travail ! Je creuse.", "To work! I'm digging."),
            Section.NOUNS to Host(CastMember.WANDERER, "Le ou la ? Je reste de marbre.", "Le or la? I remain stony-faced."),
            Section.PREPOSITIONS to Host(CastMember.DEVIL, "Dedans, dehors, en morceaux.", "Inside, outside, in pieces."),
            Section.ADVERBS to Host(CastMember.ROCKETEER, "Vite ! Droit vers le ciel !", "Quick! Straight up to the sky!"),
            Section.COGNATES to Host(CastMember.HARE, "Moi, un ami ? Bien sûr…", "Me, a friend? Of course…"),
            Section.GRAMMAR to Host(CastMember.SHAMAN, "La grammaire, c'est de la magie.", "Grammar is magic."),
            Section.SENTENCES to Host(CastMember.DREAMER, "J'ai rêvé d'une longue phrase.", "I dreamt of a long sentence."),
            Section.MIXED to Host(CastMember.MASCOT, "Un peu de tout. Je suis un chat.", "A bit of everything. I'm a cat."),
        ), CastMember.CAT_KING, CastMember.HARE)
    }
}

/** Who runs this section in the current theme. */
val Section.host get() = ThemePack.current.host(this).character

private object Palettes {
    val moonlit = CastleColors(
        backStone = listOf(rgb(0.36, 0.36, 0.62), rgb(0.52, 0.58, 0.80)), frontStone = listOf(rgb(0.27, 0.27, 0.52), rgb(0.42, 0.50, 0.70)),
        gateStone = listOf(rgb(0.45, 0.43, 0.70), rgb(0.60, 0.68, 0.84)), disc = listOf(rgb(1.0, 0.90, 0.86), rgb(0.93, 0.68, 0.70)),
        hill = listOf(rgb(0.33, 0.44, 0.46), rgb(0.20, 0.22, 0.42)), discMarks = rgb(0.86, 0.55, 0.62), light = rgb(0.98, 0.82, 0.77),
    )

    val storybook = CastColors(
        skin = rgb(0.98, 0.82, 0.74), blush = rgb(0.95, 0.52, 0.56), gold = rgb(0.97, 0.80, 0.48), steel = rgb(0.70, 0.76, 0.88),
        darkSteel = rgb(0.48, 0.54, 0.70), wood = rgb(0.58, 0.40, 0.36), plum = rgb(0.42, 0.30, 0.62), indigo = rgb(0.33, 0.36, 0.72),
        rose = rgb(0.82, 0.38, 0.50), wine = rgb(0.62, 0.16, 0.30), white = rgb(0.96, 0.95, 0.98), coal = rgb(0.15, 0.14, 0.27),
        sage = rgb(0.56, 0.78, 0.62), fur = rgb(0.52, 0.48, 0.62),
    )

    val neon = CastColors(
        skin = rgb(0.95, 0.76, 0.76), blush = rgb(1.0, 0.36, 0.62), gold = rgb(1.0, 0.90, 0.25), steel = rgb(0.62, 0.74, 0.90),
        darkSteel = rgb(0.30, 0.42, 0.66), wood = rgb(0.36, 0.30, 0.56), plum = rgb(0.40, 0.16, 0.66), indigo = rgb(0.12, 0.30, 0.62),
        rose = rgb(1.0, 0.24, 0.64), wine = rgb(0.70, 0.06, 0.40), white = rgb(0.92, 0.98, 1.0), coal = rgb(0.09, 0.06, 0.18),
        sage = rgb(0.20, 0.96, 0.84), fur = rgb(0.34, 0.36, 0.66),
    )
}
