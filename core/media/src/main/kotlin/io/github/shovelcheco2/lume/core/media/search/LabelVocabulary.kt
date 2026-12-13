package io.github.shovelcheco2.lume.core.media.search

/**
 * Portuguese search terms for the image labeler's English labels. Both go into the index, so "praia" and "beach"
 * find the same photos. Labels missing here are indexed in English only.
 */
object LabelVocabulary {
    /** Bump when the map or what the recognizers store changes, so already-read images are read again. */
    const val VERSION = 2

    const val MIN_CONFIDENCE = 0.7f

    private val PT: Map<String, String> = mapOf(
        "Beach" to "praia", "Sea" to "mar", "Lake" to "lago", "River" to "rio", "Waterfall" to "cachoeira",
        "Pool" to "piscina", "Swimming" to "natação", "Surfing" to "surfe", "Pier" to "píer", "Boat" to "barco",
        "Mountain" to "montanha", "Snow" to "neve", "Skiing" to "esqui", "Sky" to "céu", "Cloud" to "nuvem",
        "Sunset" to "pôr do sol", "Rainbow" to "arco-íris", "Lightning" to "raio", "Moon" to "lua", "Star" to "estrela",
        "Flower" to "flor", "Tree" to "árvore", "Plant" to "planta", "Garden" to "jardim", "Forest" to "floresta",
        "Grass" to "grama", "Leaf" to "folha", "Park" to "parque", "Desert" to "deserto", "Rock" to "pedra",
        "Cave" to "caverna", "Canyon" to "cânion", "Field" to "campo", "Farm" to "fazenda",
        "Dog" to "cachorro cão", "Cat" to "gato", "Bird" to "pássaro ave", "Horse" to "cavalo", "Fish" to "peixe",
        "Butterfly" to "borboleta", "Insect" to "inseto", "Bear" to "urso", "Cattle" to "gado boi vaca",
        "Duck" to "pato", "Pet" to "animal de estimação pet", "Turtle" to "tartaruga", "Shell" to "concha",
        "Food" to "comida", "Cake" to "bolo", "Bread" to "pão", "Pizza" to "pizza", "Fruit" to "fruta",
        "Vegetable" to "legume verdura", "Coffee" to "café", "Tea" to "chá", "Drink" to "bebida", "Wine" to "vinho",
        "Beer" to "cerveja", "Cookie" to "biscoito", "Dessert" to "sobremesa", "Cheeseburger" to "hambúrguer",
        "Hot dog" to "cachorro-quente", "Sushi" to "sushi", "Pasta" to "macarrão", "Juice" to "suco",
        "Candy" to "doce", "Chocolate" to "chocolate", "Ice cream" to "sorvete", "Egg" to "ovo",
        "Car" to "carro", "Bicycle" to "bicicleta", "Motorcycle" to "moto", "Bus" to "ônibus", "Train" to "trem",
        "Airplane" to "avião", "Truck" to "caminhão", "Vehicle" to "veículo", "Wheel" to "roda", "Road" to "estrada",
        "Bridge" to "ponte", "Building" to "prédio edifício", "Skyscraper" to "arranha-céu", "Church" to "igreja",
        "Tower" to "torre", "Castle" to "castelo", "Monument" to "monumento", "Statue" to "estátua",
        "Museum" to "museu", "Stadium" to "estádio", "Room" to "quarto sala", "Kitchen" to "cozinha",
        "Bathroom" to "banheiro", "Bedroom" to "quarto", "Couch" to "sofá", "Chair" to "cadeira", "Table" to "mesa",
        "Bed" to "cama", "Window" to "janela", "Door" to "porta", "Lighthouse" to "farol", "Fountain" to "fonte",
        "City" to "cidade", "Street" to "rua", "Night" to "noite", "Fireworks" to "fogos de artifício",
        "Christmas" to "natal", "Party" to "festa", "Concert" to "show concerto", "Wedding" to "casamento",
        "Birthday" to "aniversário", "Balloon" to "balão", "Toy" to "brinquedo", "Doll" to "boneca",
        "Baby" to "bebê", "Child" to "criança", "Person" to "pessoa", "Selfie" to "selfie", "Smile" to "sorriso",
        "Hand" to "mão", "Beard" to "barba", "Hair" to "cabelo", "Tattoo" to "tatuagem", "Glasses" to "óculos",
        "Sunglasses" to "óculos de sol", "Hat" to "chapéu", "Jacket" to "jaqueta casaco", "Shoe" to "sapato",
        "Dress" to "vestido", "Jeans" to "jeans", "Bag" to "bolsa", "Umbrella" to "guarda-chuva",
        "Team" to "time equipe", "Sports" to "esporte", "Soccer" to "futebol", "Football" to "futebol",
        "Basketball" to "basquete", "Tennis" to "tênis", "Running" to "corrida", "Gym" to "academia",
        "Dance" to "dança", "Musical instrument" to "instrumento musical", "Guitar" to "violão guitarra",
        "Piano" to "piano", "Musician" to "músico", "Book" to "livro", "Paper" to "papel", "Screenshot" to "captura",
        "Poster" to "cartaz", "Painting" to "pintura quadro", "Art" to "arte", "Sculpture" to "escultura",
        "Comics" to "quadrinhos", "Computer" to "computador", "Laptop" to "notebook", "Mobile phone" to "celular",
        "Television" to "televisão tv", "Camera" to "câmera", "Clock" to "relógio", "Flag" to "bandeira",
        "Bonfire" to "fogueira", "Fire" to "fogo", "Candle" to "vela", "Ice" to "gelo", "Iceberg" to "iceberg",
        "Tent" to "barraca", "Camping" to "acampamento", "Sand" to "areia", "Aquarium" to "aquário", "Zoo" to "zoológico",
        "Circus" to "circo", "Graduation" to "formatura", "Sitting" to "sentado", "Crowd" to "multidão",
        "Flowerpot" to "vaso", "Sink" to "pia", "Shelf" to "estante", "Curtain" to "cortina", "Jungle" to "selva",
        "Roller coaster" to "montanha-russa", "Waterfront" to "orla", "Bench" to "banco", "Stairs" to "escada",
        "Pillow" to "travesseiro", "Blanket" to "cobertor", "Cushion" to "almofada", "Rugby" to "rúgbi",
        "Skateboard" to "skate", "Sled" to "trenó", "Tractor" to "trator", "Factory" to "fábrica",
    )

    fun terms(labels: Collection<String>): String {
        val out = LinkedHashSet<String>()
        labels.forEach { label ->
            PT[label]?.let { SearchText.tokens(it).forEach(out::add) }
            SearchText.tokens(label).forEach(out::add)
        }
        return out.joinToString(" ")
    }

    val suggestions: Map<String, String> by lazy {
        PT.values.filter { ' ' !in it && it.length > 2 }.associateBy { SearchText.fold(it) }
    }
}
