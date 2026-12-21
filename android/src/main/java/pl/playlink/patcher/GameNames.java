package pl.playlink.patcher;

final class GameNames {
    static String title(String id){
        switch(id){
            case "com.playstation.knowledge": return Lang.t("Knowledge is Power","Wiedza to potęga");
            case "com.playstation.kipdecades": return Lang.t("Knowledge is Power: Decades","Wiedza to potęga: Dekady");
            case "com.playstation.iwyk": return Lang.t("That's You!","To jesteś Ty!");
            case "com.playstation.frantics": return Lang.t("Frantics","Szał ciał");
            case "com.napnokgames.chimparty": return Lang.t("Chimparty","Szymparty");
            case "com.melbot.melbitsworldplaylinkps4": return "Melbits World";
            case "com.thumbfood.wordhunters": return Lang.t("Wordhunters","Łowcy słów");
            case "com.superpunkgames.justdealwithit": return "Just Deal With It!";
            case "com.sony.singstar": return "SingStar Mic";
            case "com.flavourworks.ericapairing": return "Erica";
            case "com.playstation.hiddenagenda": return Lang.t("Hidden Agenda","Ukryty Plan");
            case "com.imaginati.potawar": return Lang.t("Planet of the Apes: Last Frontier","Planeta małp: Ostatnia granica");
            default: return id;
        }
    }
}
