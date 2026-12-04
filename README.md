# Iron's Spells Restricted Rarities

Mod para **Minecraft 1.20.1 (Forge)** que restringe qué rarezas de hechizos de
[Iron's Spells 'n Spellbooks](https://modrinth.com/mod/irons-spells-n-spellbooks) puede lanzar cada jugador:
`common`, `uncommon`, `rare`, `epic` y `legendary`.

Pensado para servidores con progresión: los jugadores desbloquean rarezas completando quests de
[Questlog](https://modrinth.com/mod/questlog), con comandos, functions o desde la config.

---

## 1. Cómo funciona

- Un jugador puede lanzar un hechizo de rareza *R* si **alguna** de estas tres fuentes le da *R* **o una superior**:

  | Fuente | Dónde se define | Afecta a |
  |---|---|---|
  | **Desbloqueo personal** | Comando `/spellrarity` (también desde Questlog o functions). Se guarda en los datos del jugador y se conserva al morir. | Un jugador |
  | **Lista individual** | Config del servidor, sección `individual_unlocks` | Los jugadores listados |
  | **Toggle global** | Config del servidor, sección `global_unlocks` | Todos los jugadores |

- **Desbloquear una rareza incluye las inferiores.** Con `legendary` puedes usar también `epic`, `rare`, etc.,
  aunque nunca se te haya dado `epic` explícitamente.
- Los **toggles globales no borran nada**: al desactivarlos, cada jugador vuelve a depender de su desbloqueo
  personal o de la lista individual.
- Si el hechizo está bloqueado, **no se lanza**, no gasta maná, cooldown ni pergamino, y el jugador ve en la barra de
  acción: *"Aún no has desbloqueado los hechizos de rareza Épico"*.
- Solo afecta a **jugadores**; los mobs lanzan hechizos normalmente.

> ⚠️ **Por defecto todo está bloqueado, incluso `common`.** Nada más instalar el mod nadie puede lanzar hechizos
> hasta que configures algún desbloqueo. Si quieres que `common` sea libre para todos, activa
> `global_unlocks.common = true` (ver [Casos de uso](#4-casos-de-uso)).

---

## 2. Instalación

### Requisitos
| Componente | Versión |
|---|---|
| Minecraft | 1.20.1 |
| Forge | **47.4.0 o superior** (lo exige Iron's Spells 'n Spellbooks) |
| Iron's Spells 'n Spellbooks | probado con 1.20.1-3.16.4 (más sus dependencias: Iron's Lib, Curios, GeckoLib, PlayerAnimator) |
| Questlog (opcional) | probado con 3.5.5 |

### Pasos
1. Consigue el jar del mod: `build/libs/irons_restricted_rarities-1.0.0.jar` (ver [Compilar](#8-desarrollo-y-pruebas)).
2. Cópialo en la carpeta `mods/` del **servidor**, junto a Iron's Spells 'n Spellbooks y sus dependencias.
3. Arranca el servidor una vez. Se genera la config en
   `<carpeta del mundo>/serverconfig/irons_restricted_rarities-server.toml` (normalmente `world/serverconfig/`).
4. Edita la config (sección 3) y configura cómo se desbloquean las rarezas (secciones 4 a 6).

**Clientes:** no necesitan el mod; se pueden conectar sin él. Si lo instalan, los mensajes del mod se ven en su idioma
(español o inglés); si no, se muestran en inglés.
**Un jugador / LAN:** instálalo en la carpeta `mods/` del cliente, porque ahí corre el servidor integrado.

---

## 3. Configuración

Archivo: `<mundo>/serverconfig/irons_restricted_rarities-server.toml`.
**Se recarga solo al guardar el archivo**, sin reiniciar el servidor.

```toml
[general]
	# Activa o desactiva por completo la restricción de rarezas.
	enabled = true
	# Cómo se determina la rareza al lanzar: CAST_LEVEL o SPELL_MIN_RARITY (ver sección 7).
	rarityBasis = "CAST_LEVEL"
	# Si es true, el comando /cast de Iron's también respeta la restricción.
	restrictCommandCasts = false
	# Muestra un mensaje en la barra de acción cuando se bloquea un hechizo.
	showDeniedMessage = true
	# Avisa al jugador cuando /spellrarity cambia su desbloqueo personal.
	notifyPlayerOnChange = true

# Desbloqueo GLOBAL por rareza (todos los jugadores).
[global_unlocks]
	common = false
	uncommon = false
	rare = false
	epic = false
	legendary = false

# Desbloqueos INDIVIDUALES por rareza: nombres de jugador o UUIDs (no distingue mayúsculas).
[individual_unlocks]
	common = []
	uncommon = []
	rare = []
	epic = []
	legendary = []
```

Para que **todos los mundos nuevos** empiecen con tu config, copia el archivo a la carpeta `defaultconfigs/` del
servidor: Forge lo usa como plantilla al crear un mundo.

---

## 4. Casos de uso

| Quiero… | Cómo |
|---|---|
| Que todos puedan usar `common` desde el principio | Config: `global_unlocks.common = true` |
| Un evento temporal donde todos usan `legendary` | Config: `global_unlocks.legendary = true`; al terminar, vuelve a `false` |
| Darle `rare` a un jugador, aunque esté desconectado | Config: `individual_unlocks.rare = ["Steve"]` |
| Darle `epic` a un jugador conectado | `/spellrarity grant Steve epic` |
| Darle `epic` al completar una quest | Recompensa de Questlog (sección 5) |
| Quitarle `legendary` y dejarle `epic` | `/spellrarity revoke Steve legendary` |
| Ver qué tiene desbloqueado un jugador y por qué | `/spellrarity get Steve` |
| Que un jugador vea sus propios desbloqueos | El jugador escribe `/spellrarity info` |

`revoke`, `set` y `reset` solo cambian el **desbloqueo personal**. Si el jugador también tiene la rareza por la lista
individual o por un toggle global, la conserva. `/spellrarity get` muestra cada fuente por separado.

### Comando `/spellrarity`

| Subcomando | Permiso | Efecto |
|---|---|---|
| `grant <jugadores> <rareza>` | op (2) | Sube el desbloqueo personal hasta esa rareza. Nunca lo baja: `grant uncommon` a alguien con `epic` no cambia nada |
| `revoke <jugadores> <rareza>` | op (2) | Quita esa rareza y las superiores. `revoke rare` a alguien con `epic` lo deja en `uncommon` |
| `set <jugadores> <rareza\|none>` | op (2) | Fija el desbloqueo personal exacto |
| `reset <jugadores>` | op (2) | Borra el desbloqueo personal |
| `get <jugador>` | op (2) | Muestra el desbloqueo efectivo, el personal, el de la lista y el global. Devuelve 0 (ninguna) … 5 (legendary) |
| `check <jugador> <rareza>` | op (2) | Tiene éxito solo si el jugador puede usar esa rareza (útil con `execute store success`) |
| `info` | todos | El jugador ve sus propios desbloqueos |

`<jugadores>` acepta selectores (`@s`, `@a`, `@p`…) o nombres, pero **solo de jugadores conectados**. Para jugadores
desconectados usa la lista individual de la config.

---

## 5. Desbloquear rarezas con Questlog

Questlog puede ejecutar comandos como recompensa (`questlog:command`), así que basta con que la recompensa llame a
`/spellrarity grant`.

1. Crea un archivo JSON en `config/questlog/quests/` (carpeta `config` del **servidor**, no la del mundo).
   El ID de la quest es `questlog:<nombre del archivo>`.
2. Añade la recompensa con el comando:
   - `@s` es el jugador que completó la quest.
   - `permission_level: 2` permite ejecutarlo aunque el jugador no sea op (es el valor por defecto de Questlog).
   - Con `auto_claim: true` el desbloqueo se aplica al completar la quest. Con `false`, el jugador tiene que pulsar
     el botón de recoger recompensa en el Questlog.
3. Ejecuta `/questlog reload` o reinicia el servidor.

Ejemplo completo (`examples/questlog/quests/unlock_epic_spells.json`):

```json
{
  "title": "El poder épico",
  "description": "Derrota 10 Wither Skeletons para dominar la magia épica.",
  "icon": "irons_spellbooks:epic_ink",
  "objectives": [
    { "type": "questlog:entity_kill", "entity": "minecraft:wither_skeleton", "required_amount": 10 }
  ],
  "rewards": [
    {
      "type": "questlog:command",
      "command": "/spellrarity grant @s epic",
      "permission_level": 2,
      "auto_claim": true,
      "name": "Desbloquea hechizos Épicos"
    }
  ]
}
```

**Cadena de progresión:** para que la quest de `legendary` aparezca solo después de completar la de `epic`, añade a
la quest de `legendary` el requisito:

```json
"requirements": [
  { "type": "questlog:quest_complete", "quest": "questlog:unlock_epic_spells" }
]
```

> Si se reinicia el progreso de una quest con `/questlog progress reset`, el desbloqueo **no** se quita
> automáticamente; usa `/spellrarity revoke` o `reset`.

---

## 6. Desbloquear con functions, advancements o command blocks

Cualquier cosa que pueda ejecutar comandos puede desbloquear rarezas.

**Function de un datapack** (`world/datapacks/<pack>/data/miservidor/functions/desbloquear_rare.mcfunction`;
en 1.20.1 la carpeta se llama `functions` y el datapack necesita su `pack.mcmeta` con `"pack_format": 15`):

```mcfunction
spellrarity grant @s rare
```

Se puede llamar desde:
- Questlog: `"command": "/function miservidor:desbloquear_rare"`.
- Un advancement vanilla, en su recompensa: `"rewards": { "function": "miservidor:desbloquear_rare" }`.
- Command blocks u otras functions.

**Consultar el desbloqueo desde functions** (por ejemplo, para mostrarlo en un scoreboard o condicionar algo):

```mcfunction
# (una sola vez) scoreboard objectives add tiene_epic dummy
# (una sola vez) scoreboard objectives add rareza_hechizos dummy

# 1 si puede usar epic, 0 si no
execute store success score @s tiene_epic run spellrarity check @s epic
# 0 = ninguna, 1 = common … 5 = legendary (rareza efectiva, sumando todas las fuentes)
execute store result score @s rareza_hechizos run spellrarity get @s
```

---

## 7. Cómo se determina la rareza de un hechizo

En Iron's Spells la rareza depende del **nivel** del hechizo: un hechizo con varios niveles es `legendary` en su
nivel máximo. La opción `rarityBasis` decide qué rareza se compara:

- **`CAST_LEVEL`** (por defecto): la rareza del nivel con el que se lanza, la misma que muestran pergaminos y libros.
  Incluye las bonificaciones de nivel de accesorios (Curios) y de otros mods, que pueden subir la rareza.
- **`SPELL_MIN_RARITY`**: la rareza mínima del hechizo, sin importar el nivel. Un hechizo que empieza en
  `common` se puede lanzar a cualquier nivel con solo `common` desbloqueado.

El comando `/cast` de Iron's (para admins) ignora la restricción salvo que actives `restrictCommandCasts`.

---

## 8. Desarrollo y pruebas

Requisitos: **JDK 17**. Gradle 8.8 viene con el wrapper (`./gradlew`).
**No uses Gradle 9**, porque ForgeGradle 6 no lo soporta. Si tu IDE cambia `gradle/wrapper/gradle-wrapper.properties`
a otra versión, revierte el cambio.

```bash
# 1. Descarga los jars de las dependencias desde Modrinth (verifica su SHA-1).
#    libs/          -> Iron's Spellbooks e Iron's Lib (para compilar)
#    libs/runtime/  -> Curios, GeckoLib, PlayerAnimator, Questlog, Cloth Config (para el servidor de pruebas)
./scripts/descargar-dependencias.sh

# 2. Compila. El jar queda en build/libs/ (sin las pruebas).
./gradlew build

# 3. Pruebas automáticas: levanta un servidor Forge real con todos los mods, ejecuta los GameTests y se cierra.
./gradlew runGameTestServer
```

Los GameTests (`src/main/java/.../gametest/RarityGameTests.java`) usan jugadores simulados y cubren: config por
defecto, `enabled`, `rarityBasis`, inclusión de rarezas inferiores, toggles globales, lista por nombre y UUID, todos los subcomandos,
`execute store`, permisos, `/cast`, persistencia al reaparecer, un lanzamiento real de un hechizo de Iron's y la
integración con Questlog (incluido el ejemplo de la sección 5).

Para probar a mano con `./gradlew runServer`, antes tienes que aceptar el EULA de Minecraft creando
`run/eula.txt` con `eula=true`.

### Estructura
| Archivo | Qué hace |
|---|---|
| `event/CastRestrictionHandler.java` | Cancela `SpellPreCastEvent` de Iron's si la rareza está bloqueada |
| `RarityAccess.java` | Combina las tres fuentes de desbloqueo y guarda el desbloqueo personal |
| `config/RarityConfig.java` | Config del servidor |
| `command/SpellRarityCommand.java` | Comando `/spellrarity` |
| `gametest/RarityGameTests.java` | Pruebas de integración (no se incluyen en el jar) |

## Licencia

[MIT](LICENSE).
