package com.eduproxx29.bloodmoon;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class LoreBooks {

    private final NamespacedKey bookKey;

    private static final String[] TITLES = {
        "Crónica I - El Gigante",
        "Crónica II - La Noche",
        "Crónica III - El Rey",
        "Crónica IV - Fuego y Rayo",
        "Crónica V - Suministros",
        "Crónica VI - El Refugio",
        "Crónica VII - El Centinela",
        "Crónica VIII - El Despertar",
        "Crónica IX - La Sangre",
        "Crónica X - El Último Sello"
    };

    private static final String[] PAGES = {
        "No sabíamos de dónde venía. Medía diez bloques de alto y su armadura de oro brillaba incluso bajo el polvo del camino. Cuando se desplomó frente a nosotros, no murió en paz: su sangre tiñó el cielo y apagó el sol. La Luna Roja ha despertado.",
        "Han pasado horas y el amanecer no llega. Nuestros ojos se han acostumbrado a la oscuridad, como si una maldición nos obligara a ver todo lo que se acerca. Los muertos ya no se queman; ahora caminan con más fuerza y susurran el nombre de su antiguo señor.",
        "Antes de la plaga existió un monarca obsesionado con el cielo y la guerra. Se hizo forjar una armadura de oro puro para no caer jamás. Cuando el rayo tocó su trono, no lo mató: lo convirtió en el primer Rey Zombie.",
        "No intenten pelear con él a campo abierto. Los antiguos sobrevivientes escribieron que el Rey no solo ordena a las hordas: dispara flechas de fuego que queman la tierra y alza su brazo para hacer caer rayos del cielo sobre quienes lo desafían.",
        "Si estás leyendo esto, encontraste uno de nuestros cofres. Los dejamos caer para que tengan armas, pociones y valor. La verdadera pelea no está aquí afuera; se acerca el séptimo día, cuando la Luna Roja alcanzará su punto más alto.",
        "Los exploradores hallaron su base oculta entre las ruinas. Allí duerme su ejército y allí descansa su mayor secreto. Nadie ha logrado entrar y salir con vida mientras el Rey siga en pie con toda su fuerza.",
        "El cielo también escuchó la guerra. Para frenar al Rey de los diez bloques, se forjó un Gólem celestial hecho de hierro y furia antigua. En el séptimo día caerá del firmamento, pero aterrizará dormido, esperando una señal para despertar.",
        "El Gólem no responderá a las espadas ni a la pólvora. Solo los recuerdos de esta guerra pueden encender su núcleo. Reúnan las diez crónicas, acérquense a su cuerpo inmóvil y entréguenlas para activar su modo Berserker.",
        "Antes de llevar las diez crónicas al Gólem, deberán herir al Rey Zombie. Solo cuando lo debiliten podrán arrebatarle el último libro que guarda en su base. Aguanten sus flechas de fuego, esquiven los rayos y no miren atrás.",
        "Si tienes este libro en tus manos, el Rey ha sangrado y su trono está al borde de caer. Lleva esta décima crónica junto a las otras nueve hacia el Gólem caído del cielo. Despierta a la bestia de hierro y que el amanecer vuelva a este mundo."
    };

    public LoreBooks(JavaPlugin plugin) {
        this.bookKey = new NamespacedKey(plugin, "bloodmoon_book_id");
    }

    public ItemStack createBook(int number) {
        int index = Math.max(1, Math.min(10, number)) - 1;
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        if (meta != null) {
            meta.setTitle(TITLES[index]);
            meta.setAuthor("Archivo de la Luna Roja");
            meta.addPages(Component.text(PAGES[index]));
            meta.getPersistentDataContainer().set(bookKey, PersistentDataType.INTEGER, index + 1);
            book.setItemMeta(meta);
        }
        return book;
    }

    public int getBookId(ItemStack item) {
        if (item == null || item.getType() != Material.WRITTEN_BOOK || !item.hasItemMeta()) {
            return -1;
        }
        Integer id = item.getItemMeta().getPersistentDataContainer().get(bookKey, PersistentDataType.INTEGER);
        return id != null ? id : -1;
    }
}
