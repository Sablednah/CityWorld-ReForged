package me.daddychurchill.CityWorld.Plugins;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;


import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldSettings;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.WorldText;

public class OdonymProvider_Normal extends OdonymProvider {

	public OdonymProvider_Normal(int seed) {
		super(seed);
		this.settings = null;
	}

	/** The world's settings: its lists are laid over a language's as they are over the compiled ones. */
	private final CityWorldSettings settings;

	/** The language the lists below were last put together for (8.1); the compiled ones are English. */
	private volatile WorldText text = WorldText.ENGLISH;

	/**
	 * Puts the lists together for the world's language, the first time a name is asked for in it: a language's own
	 * lists stand in for the compiled ones, and the settings' lists replace (or add to) those as before. English is
	 * the lists as compiled, so a world with no language names everything as it always did.
	 */
	private WorldText ready(CityWorldGenerator generator) {
		if (settings == null)
			return text; // the compiled lists alone
		WorldText wanted = generator.text();
		if (wanted == text)
			return text;
		synchronized (this) {
			if (wanted == text)
				return text;
			OdonymProvider_Normal own = new OdonymProvider_Normal(0); // the compiled lists
			boolean append = settings.namesAppend;
			villagerPrefixes = override(append, settings.villagerGivenNames, wanted.list("villagerGivenNames", own.villagerPrefixes));
			villagerSuffixes = override(append, settings.villagerSurnames, wanted.list("villagerSurnames", own.villagerSuffixes));
			streetTerms = override(append, settings.streetTerms, wanted.list("streetTerms", own.streetTerms));
			streetPrefixes = override(append, settings.streetPrefixes, wanted.list("streetPrefixes", own.streetPrefixes));
			streetStarts = override(append, settings.streetStarts, wanted.list("streetStarts", own.streetStarts));
			streetNamesAdded = !append && !settings.streetStarts.isEmpty() ? List.of()
					: wanted.list("streetNamesAdded", wanted.isEnglish() ? own.streetNamesAdded : List.of());
			streetEnds = override(append, settings.streetEnds, wanted.list("streetEnds", own.streetEnds));
			streetSuffixes = override(append, settings.streetSuffixes, wanted.list("streetSuffixes", own.streetSuffixes));
			fossilPrefixes = override(append, settings.fossilPrefixes, wanted.list("fossilPrefixes", own.fossilPrefixes));
			fossilSuffixes = override(append, settings.fossilSuffixes, wanted.list("fossilSuffixes", own.fossilSuffixes));
			// trades' own surnames are an English habit (Fletcher, Mason): a language has them only if its file does
			Map<String, List<String>> trades = wanted.isEnglish() ? defaultProfessionSurnames()
					: overrideProfessions(false, wanted.list("professionNames", List.of()), new HashMap<>());
			professionSurnames = overrideProfessions(append, settings.professionNames, trades);
			text = wanted;
			return wanted;
		}
	}

	/**
	 * Applies a world's per-datapack name overrides (P7). Each of the nine lists is replaced only if
	 * the settings carry a non-empty one for it; otherwise the hundreds of compiled defaults below
	 * stand — upstream's "take the configured list, else keep the hardcoded one" fallback.
	 */
	public OdonymProvider_Normal(int seed, CityWorldSettings settings) {
		super(seed);
		this.settings = settings;
		boolean append = settings.namesAppend;
		villagerPrefixes = override(append, settings.villagerGivenNames, villagerPrefixes);
		villagerSuffixes = override(append, settings.villagerSurnames, villagerSuffixes);
		streetTerms = override(append, settings.streetTerms, streetTerms);
		streetPrefixes = override(append, settings.streetPrefixes, streetPrefixes);
		streetStarts = override(append, settings.streetStarts, streetStarts);
		if (!append && !settings.streetStarts.isEmpty())
			streetNamesAdded = List.of(); // a datapack that replaces the street names replaces these too
		streetEnds = override(append, settings.streetEnds, streetEnds);
		streetSuffixes = override(append, settings.streetSuffixes, streetSuffixes);
		fossilPrefixes = override(append, settings.fossilPrefixes, fossilPrefixes);
		fossilSuffixes = override(append, settings.fossilSuffixes, fossilSuffixes);
		professionSurnames = overrideProfessions(append, settings.professionNames);
	}

	// --- role-themed worker surnames (employed villagers) --------------------------------------

	/**
	 * Occupational surnames keyed by vanilla profession id path — a fletcher becomes "… Fletcher", a
	 * fisher "… Angler". The compiled defaults below stand unless a datapack supplies {@code
	 * professionNames} entries (each {@code "profession:Surname"}); those <em>replace</em> the pool for
	 * the professions they name (or, with {@code namesAppend}, add to it), exactly like the other lists.
	 */
	private Map<String, List<String>> professionSurnames = defaultProfessionSurnames();

	private static Map<String, List<String>> defaultProfessionSurnames() {
		Map<String, List<String>> m = new HashMap<>();
		m.put("farmer", new ArrayList<>(Arrays.asList("Farmer", "Fields", "Plowman", "Hayward", "Barleycorn")));
		m.put("fisherman", new ArrayList<>(Arrays.asList("Fisher", "Angler", "Netter", "Rivers", "Salmon")));
		m.put("fletcher", new ArrayList<>(Arrays.asList("Fletcher", "Bowman", "Arrow", "Quill")));
		m.put("cartographer", new ArrayList<>(Arrays.asList("Carter", "Mapp", "Chandler", "Compass")));
		m.put("mason", new ArrayList<>(Arrays.asList("Mason", "Stone", "Cobb", "Slate")));
		m.put("armorer", new ArrayList<>(Arrays.asList("Armorer", "Steele", "Plate", "Mail")));
		m.put("weaponsmith", new ArrayList<>(Arrays.asList("Blade", "Sharpe", "Swords", "Hammer")));
		m.put("toolsmith", new ArrayList<>(Arrays.asList("Smith", "Wright", "Cooper", "Nail")));
		m.put("butcher", new ArrayList<>(Arrays.asList("Butcher", "Marrow", "Bonner", "Chine")));
		m.put("leatherworker", new ArrayList<>(Arrays.asList("Tanner", "Skinner", "Hyde", "Buckle")));
		m.put("cleric", new ArrayList<>(Arrays.asList("Cleric", "Bishop", "Priestley", "Monk")));
		m.put("shepherd", new ArrayList<>(Arrays.asList("Shepherd", "Wooley", "Weaver", "Lamb")));
		m.put("librarian", new ArrayList<>(Arrays.asList("Clarke", "Reader", "Booker", "Page")));
		return m;
	}

	/** Fold the datapack's {@code "profession:Surname"} entries onto the compiled pools (replace, or add if append). */
	private static Map<String, List<String>> overrideProfessions(boolean append, List<String> configured) {
		return overrideProfessions(append, configured, defaultProfessionSurnames());
	}

	private static Map<String, List<String>> overrideProfessions(boolean append, List<String> configured,
			Map<String, List<String>> result) {
		if (configured == null || configured.isEmpty())
			return result;
		Map<String, List<String>> parsed = new HashMap<>();
		for (String entry : configured) {
			int at = entry.indexOf(':');
			if (at <= 0 || at >= entry.length() - 1)
				continue; // skip malformed "profession:Surname"
			String prof = entry.substring(0, at).trim().toLowerCase(Locale.ROOT);
			String surname = entry.substring(at + 1).trim();
			if (!prof.isEmpty() && !surname.isEmpty())
				parsed.computeIfAbsent(prof, k -> new ArrayList<>()).add(surname);
		}
		for (Map.Entry<String, List<String>> e : parsed.entrySet())
			if (append)
				result.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).addAll(e.getValue());
			else
				result.put(e.getKey(), e.getValue()); // named professions replaced; the rest keep defaults
		return result;
	}

	/**
	 * Resolves one configured list against its hardcoded default: empty keeps the default; otherwise
	 * the configured list replaces it, or — when {@code append} — is added onto the default.
	 */
	private static List<String> override(boolean append, List<String> configured, List<String> hardcoded) {
		if (configured.isEmpty())
			return hardcoded;
		if (!append)
			return new ArrayList<>(configured);
		List<String> combined = new ArrayList<>(hardcoded);
		combined.addAll(configured);
		return combined;
	}

	@Override
	public String[] generateNorthSouthStreetOdonym(CityWorldGenerator generator, int x, int z) {
		WorldText text = ready(generator);
		int streetN = generateStreetNumber(z);
		String[] result = new String[4];
		result[0] = generateNumericPrefix(streetN, getNorth(), getSouth());
		result[1] = generateNumericName(streetN, getMain());
		result[2] = text.say("street.numbered", "Street");
		result[3] = generateStreetBlockNumbers(x);
		// a language lays the parts out its own way ("|{direction}{name}{suffix}|": one line, 北12街)
		if (text.has("format.street.numbered"))
			return WorldText.lines(text.fill("format.street.numbered", "", "direction", result[0], "name", result[1],
					"suffix", result[2]), 4);
		return result;
	}

	private String generateStreetBlockNumbers(int i) {
		// TODO need to work on orientation
//		int streetN = generateStreetNumber(i);
//		if (i < 0)
//			return Math.abs(streetN * 100) + "<->" + Math.abs((streetN + 1) * 100);
//		else
//			return Math.abs((streetN - 1) * 100) + "<->" + Math.abs(streetN * 100);
		return "";
	}

	private int generateStreetNumber(int chunkN) {
		return (Math.max(0, Math.abs(chunkN - 2) + 2) / 5) * (chunkN < 0 ? -1 : 1); // normalize it and then re-sign it
	}

	/** The English ordinal ending of a number: 1st, 2nd, 3rd, 4th, 11th, 12th, 13th, 21st, 112th. */
	static String englishEnding(int n) {
		if (n % 100 >= 11 && n % 100 <= 13)
			return "th";
		switch (n % 10) {
		case 1:
			return "st";
		case 2:
			return "nd";
		case 3:
			return "rd";
		default:
			return "th";
		}
	}

	private String generateNumericName(int streetN, String central) {
		if (streetN == 0)
			return central;
		else if (text.has("format.ordinal")) {
			// a number that is written its own way has a word of its own (French: format.ordinal.1 is "1re")
			String n = Integer.toString(Math.abs(streetN));
			// {th} is the English ending of that number (st, nd, rd, th), for a language that counts as English does
			return text.has("format.ordinal." + n) ? text.say("format.ordinal." + n, n)
					: text.fill("format.ordinal", "", "n", n, "th", englishEnding(Math.abs(streetN)));
		}
		else {
			streetN = Math.abs(streetN);
			switch (streetN % 10) {
			case 1:
				return streetN + "st";
			case 2:
				return streetN + "nd";
			case 3:
				return streetN + "rd";
			// case 4:
			// return streetN + "th";
			// case 5:
			// return streetN + "th";
			// case 6:
			// return streetN + "th";
			// case 7:
			// return streetN + "th";
			// case 8:
			// return streetN + "th";
			// case 9:
			// return streetN + "th";
			// case 9:
			// return streetN + "th";
			default:
				return streetN + "th";
			}
		}
	}

	private String generateNumericPrefix(int streetN, String negative, String positive) {
		if (streetN == 0)
			return "";
		else
			return streetN < 0 ? negative : positive;
	}

	@Override
	public String[] generateWestEastStreetOdonym(CityWorldGenerator generator, int x, int z) {
		WorldText text = ready(generator);
		int streetN = generateStreetNumber(x);
		Random random = getRandomFor(streetN);
		String[] result = new String[4];
		String direction = streetN == 0 ? "" : streetN < 0 ? getWest() : getEast();
		String before = streetN == 0 ? "" : getPrefixPart(random); // " Mount", " Fort" or nothing
		result[0] = direction + before;
		result[1] = generateStreetNamedName(random, streetN, getCentral());
		result[2] = getSuffixPart(random, streetN);
		result[3] = generateStreetBlockNumbers(z);

		// The added names get their turn from one more roll, drawn after all the others, rather than by
		// joining streetStarts. A street's name is worked out afresh in every chunk it crosses, so growing
		// the list would re-pick nearly every street and new chunks would disagree with signs already
		// standing in explored ones. This way only the streets that land on an added name change.
		if (streetN != 0 && !streetNamesAdded.isEmpty()) {
			int roll = random.nextInt(streetStarts.size() + streetNamesAdded.size());
			if (roll >= streetStarts.size())
				result[1] = streetNamesAdded.get(roll - streetStarts.size()); // whole, with no "-ville" ending
		}
		// a language lays the parts out its own way ("|{name}{direction}{suffix}|": one line, 中山东路)
		if (text.has("format.street.named"))
			return WorldText.lines(text.fill("format.street.named", "", "direction", direction, "prefix", before.trim(),
					"name", result[1], "suffix", result[2]), 4);
		return result;
	}

	private String getPrefixPart(Random random) {
		if (streetPrefixes.isEmpty())
			return ""; // a language with none of these
		int pick = random.nextInt(streetPrefixes.size() * 2);
		if (pick < streetPrefixes.size())
			return " " + getName(streetPrefixes, pick, "");
		else
			return "";
	}

	private String generateStreetNamedName(Random random, int streetN, String central) {
		if (streetN == 0)
			return central;
		else {
			return getStartingPart(random) + getEndingPart(random);
		}
	}

	private String getStartingPart(Random random) {
		return getName(streetStarts, random, "Van");
	}

	private String getEndingPart(Random random) {
		if (streetEnds.isEmpty())
			return ""; // a language whose street names are whole
		int pick = random.nextInt(streetEnds.size() * 3 / 2);
		if (pick < streetEnds.size())
			return getName(streetEnds, pick, "Brocklin");
		else
			return "";
	}

	private String getSuffixPart(Random random, int streetN) {
		if (streetN == 0)
			return getName(streetSuffixes, 0, "Street");
		else
			return getName(streetSuffixes, random, "Street");
	}

	@Override
	public String[] generateFossilOdonym(CityWorldGenerator generator, Odds odds) {
		ready(generator);
		String[] result = new String[4];

		String prefix = getName(fossilPrefixes, odds, "Dino");
//		String middle = getFossilMiddlePart(odds);
		String suffix = getName(fossilSuffixes, odds, "saur");

//		result[1] = smartConcat(odds, smartConcat(odds, prefix, middle), suffix);
		result[1] = smartConcat(odds, prefix, suffix);
		return result;
	}

	private String smartConcat(Odds odds, String first, String second) {
		if (second.isEmpty() || !text.isEnglish())
			return first + second; // the overlap rule below is for Latin endings ("Bronto" + "osaurus")
		else if (first.endsWith(second.substring(1)))// && odds.flipCoin())
			return first + second.substring(2, second.length() - 1);
		else
			return first + second;
	}

	@Override
	public String generateVillagerName(CityWorldGenerator generator, Odds odds) {
		return fullName(generator, generateGivenName(generator, odds), generateSurname(generator, odds));
	}

	@Override
	public String generateGivenName(CityWorldGenerator generator, Odds odds) {
		ready(generator);
		return villagerPrefixes.get(odds.getRandomInt(villagerPrefixes.size()));
	}

	@Override
	public String generateSurname(CityWorldGenerator generator, Odds odds) {
		ready(generator);
		return villagerSuffixes.get(odds.getRandomInt(villagerSuffixes.size()));
	}

	@Override
	public String generateWorkerName(CityWorldGenerator generator, Odds odds, String professionPath) {
		WorldText text = ready(generator);
		String given = villagerPrefixes.get(odds.getRandomInt(villagerPrefixes.size()));
		List<String> pool = professionSurnames.get(professionPath.toLowerCase(Locale.ROOT));
		String surname = (pool != null && !pool.isEmpty())
				? pool.get(odds.getRandomInt(pool.size()))
				: text.isEnglish() ? capitalize(professionPath) // a trade with no pool: its own name (Nitwit)
						: villagerSuffixes.get(odds.getRandomInt(villagerSuffixes.size()));
		return fullName(generator, given, surname);
	}

	private static String capitalize(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private static final String[] SHOP_ADJ = { "Golden", "Old", "Royal", "Copper", "Green", "Corner", "Grand",
			"Market", "Silver", "Merry" };

	@Override
	public String[] generateShopName(CityWorldGenerator generator, Odds odds, String tradeLabel) {
		WorldText text = ready(generator);
		String surname = villagerSuffixes.get(odds.getRandomInt(villagerSuffixes.size()));
		tradeLabel = text.label("trade", tradeLabel);
		List<String> patterns = text.list("shopPatterns");
		if (patterns != null && !patterns.isEmpty()) { // a language's own shop names ("{surname}记|{trade}")
			String pattern = patterns.get(odds.getRandomInt(patterns.size()));
			List<String> adjectives = text.list("shopAdjectives", Arrays.asList(SHOP_ADJ));
			String adjective = adjectives.isEmpty() ? "" : adjectives.get(odds.getRandomInt(adjectives.size()));
			return WorldText.lines(pattern.replace("{surname}", surname).replace("{adjective}", adjective)
					.replace("{trade}", tradeLabel == null ? "" : tradeLabel), 1);
		}
		switch (odds.getRandomInt(4)) {
		case 0:
			return new String[] { surname + " &", "Sons", tradeLabel };
		case 1:
			return new String[] { surname + "'s", tradeLabel };
		case 2:
			return new String[] { "The " + SHOP_ADJ[odds.getRandomInt(SHOP_ADJ.length)], tradeLabel };
		default:
			return new String[] { "Ye Olde", tradeLabel };
		}
	}

	private final String tagVillagerPrefixes = "VillagerGivenNames";
	private final String tagVillagerSuffixes = "VillagerSurnames";

	private final String tagFossilPrefixes = "FossilPrefixes";
	private final String tagFossilSuffixes = "FossilSuffixes";

	private final String tagStreetTerms = "StreetTerms";
	private final String tagStreetPrefixes = "StreetPrefixes";
	private final String tagStreetStarts = "StreetStarts";
	private final String tagStreetEnds = "StreetEnds";
	private final String tagStreetSuffixes = "StreetSuffixes";

	private List<String> villagerPrefixes = createList(
			// these should be more global but it is hard to find the world wide list of the
			// most popular names, if you find one send it my way

			// first hundred from http://names.mongabay.com/female_names.htm
			"Mary", "Patricia", "Linda", "Barbara", "Elizabeth", "Jennifer", "Maria", "Susan", "Margaret", "Dorothy",
			"Lisa", "Nancy", "Karen", "Betty", "Helen", "Sandra", "Donna", "Carol", "Ruth", "Sharon", "Michelle",
			"Laura", "Sarah", "Kimberly", "Deborah", "Jessica", "Shirley", "Cynthia", "Angela", "Melissa", "Brenda",
			"Amy", "Anna", "Rebecca", "Virginia", "Kathleen", "Pamela", "Martha", "Debra", "Amanda", "Stephanie",
			"Carolyn", "Christine", "Marie", "Janet", "Catherine", "Frances", "Ann", "Joyce", "Diane", "Alice", "Julie",
			"Heather", "Teresa", "Doris", "Gloria", "Evelyn", "Jean", "Cheryl", "Mildred", "Katherine", "Joan",
			"Ashley", "Judith", "Rose", "Janice", "Kelly", "Nicole", "Judy", "Christina", "Kathy", "Theresa", "Beverly",
			"Denise", "Tammy", "Irene", "Jane", "Lori", "Rachel", "Marilyn", "Andrea", "Kathryn", "Louise", "Sara",
			"Anne", "Jacqueline", "Wanda", "Bonnie", "Julia", "Ruby", "Lois", "Tina", "Phyllis", "Norma", "Paula",
			"Diana", "Annie", "Lillian", "Emily", "Robin", "Peggy", "Crystal", "Gladys", "Rita", "Dawn", "Connie",
			"Florence", "Tracy", "Edna", "Tiffany", "Carmen", "Rosa", "Cindy", "Grace", "Wendy", "Victoria", "Edith",
			"Kim", "Sherry", "Sylvia", "Josephine", "Thelma", "Shannon", "Sheila", "Ethel", "Ellen", "Elaine",
			"Marjorie", "Carrie", "Charlotte", "Monica", "Esther", "Pauline", "Emma", "Juanita", "Anita", "Rhonda",
			"Hazel", "Amber", "Eva", "Debbie", "April", "Leslie", "Clara", "Lucille", "Jamie", "Joanne", "Eleanor",
			"Valerie", "Danielle", "Megan", "Alicia", "Suzanne", "Michele", "Gail", "Bertha", "Darlene", "Veronica",
			"Jill", "Erin", "Geraldine", "Lauren", "Cathy", "Joann", "Lorraine", "Lynn", "Sally", "Regina", "Erica",
			"Beatrice", "Dolores", "Bernice", "Audrey", "Yvonne", "Annette", "June", "Samantha", "Marion", "Dana",
			"Stacy", "Ana", "Renee", "Ida", "Vivian", "Roberta", "Holly", "Brittany", "Melanie", "Loretta", "Yolanda",
			"Jeanette", "Laurie", "Katie", "Kristen", "Vanessa", "Alma", "Sue", "Elsie", "Beth", "Jeanne",

			// first hundred from http://names.mongabay.com/male_names.htm
			"James", "John", "Robert", "Michael", "William", "David", "Richard", "Charles", "Joseph", "Thomas",
			"Christopher", "Daniel", "Paul", "Mark", "Donald", "George", "Kenneth", "Steven", "Edward", "Brian",
			"Ronald", "Anthony", "Kevin", "Jason", "Matthew", "Gary", "Timothy", "Jose", "Larry", "Jeffrey", "Frank",
			"Scott", "Eric", "Stephen", "Andrew", "Raymond", "Gregory", "Joshua", "Jerry", "Dennis", "Walter",
			"Patrick", "Peter", "Harold", "Douglas", "Henry", "Carl", "Arthur", "Ryan", "Roger", "Joe", "Juan", "Jack",
			"Albert", "Jonathan", "Justin", "Terry", "Gerald", "Keith", "Samuel", "Willie", "Ralph", "Lawrence",
			"Nicholas", "Roy", "Benjamin", "Bruce", "Brandon", "Adam", "Harry", "Fred", "Wayne", "Billy", "Steve",
			"Louis", "Jeremy", "Aaron", "Randy", "Howard", "Eugene", "Carlos", "Russell", "Bobby", "Victor", "Martin",
			"Ernest", "Phillip", "Todd", "Jesse", "Craig", "Alan", "Shawn", "Clarence", "Sean", "Philip", "Chris",
			"Johnny", "Earl", "Jimmy", "Antonio", "Danny", "Bryan", "Tony", "Luis", "Mike", "Stanley", "Leonard",
			"Nathan", "Dale", "Manuel", "Rodney", "Curtis", "Norman", "Allen", "Marvin", "Vincent", "Glenn", "Jeffery",
			"Travis", "Jeff", "Chad", "Jacob", "Lee", "Melvin", "Alfred", "Kyle", "Francis", "Bradley", "Jesus",
			"Herbert", "Frederick", "Ray", "Joel", "Edwin", "Don", "Eddie", "Ricky", "Troy", "Randall", "Barry",
			"Alexander", "Bernard", "Mario", "Leroy", "Francisco", "Marcus", "Micheal", "Theodore", "Clifford",
			"Miguel", "Oscar", "Jay", "Jim", "Tom", "Calvin", "Alex", "Jon", "Ronnie", "Bill", "Lloyd", "Tommy", "Leon",
			"Derek", "Warren", "Darrell", "Jerome", "Floyd", "Leo", "Alvin", "Tim", "Wesley", "Gordon", "Dean", "Greg",
			"Jorge", "Dustin", "Pedro", "Derrick", "Dan", "Lewis", "Zachary", "Corey", "Herman", "Maurice", "Vernon",
			"Roberto", "Clyde", "Glen", "Hector", "Shane", "Ricardo", "Sam", "Rick", "Lester", "Brent", "Ramon",
			"Charlie", "Tyler", "Gilbert", "Gene",

			// the owner's own
			"Sable", "SableDnah", "Cara", "Cara Samara", "Bil");

	private List<String> villagerSuffixes = createList(
			// these should be more global but it is hard to find the world wide list of the
			// most popular names, if you find one send it my way

			// first hundred from http://names.mongabay.com/data/1000.html
			"Smith", "Johnson", "Williams", "Jones", "Brown", "Davis", "Miller", "Wilson", "Moore", "Taylor",
			"Anderson", "Thomas", "Jackson", "White", "Harris", "Martin", "Thompson", "Garcia", "Martinez", "Robinson",
			"Clark", "Rodriguez", "Lewis", "Lee", "Walker", "Hall", "Allen", "Young", "Hernandez", "King", "Wright",
			"Lopez", "Hill", "Scott", "Green", "Adams", "Baker", "Gonzalez", "Nelson", "Carter", "Mitchell", "Perez",
			"Roberts", "Turner", "Phillips", "Campbell", "Parker", "Evans", "Edwards", "Collins", "Stewart", "Sanchez",
			"Morris", "Rogers", "Reed", "Cook", "Morgan", "Bell", "Murphy", "Bailey", "Rivera", "Cooper", "Richardson",
			"Cox", "Howard", "Ward", "Torres", "Peterson", "Gray", "Ramirez", "James", "Watson", "Brooks", "Kelly",
			"Sanders", "Price", "Bennett", "Wood", "Barnes", "Ross", "Henderson", "Coleman", "Jenkins", "Perry",
			"Powell", "Long", "Patterson", "Hughes", "Flores", "Washington", "Butler", "Simmons", "Foster", "Gonzales",
			"Bryant", "Alexander", "Russell", "Griffin", "Diaz", "Hayes", "Myers", "Ford", "Hamilton", "Graham",
			"Sullivan", "Wallace", "Woods", "Cole", "West", "Jordan", "Owens", "Reynolds", "Fisher", "Ellis",
			"Harrison", "Gibson", "Mcdonald", "Cruz", "Marshall", "Ortiz", "Gomez", "Murray", "Freeman", "Wells",
			"Webb", "Simpson", "Stevens", "Tucker", "Porter", "Hunter", "Hicks", "Crawford", "Henry", "Boyd", "Mason",
			"Morales", "Kennedy", "Warren", "Dixon", "Ramos", "Reyes", "Burns", "Gordon", "Shaw", "Holmes", "Rice",
			"Robertson", "Hunt", "Black", "Daniels", "Palmer", "Mills", "Nichols", "Grant", "Knight", "Ferguson",
			"Rose", "Stone", "Hawkins", "Dunn", "Perkins", "Hudson", "Spencer", "Gardner", "Stephens", "Payne",
			"Pierce", "Berry", "Matthews", "Arnold", "Wagner", "Willis", "Ray", "Watkins", "Olson", "Carroll", "Duncan",
			"Snyder", "Hart", "Cunningham", "Bradley", "Lane", "Andrews", "Ruiz", "Harper", "Fox", "Riley", "Armstrong",
			"Carpenter", "Weaver", "Greene", "Lawrence", "Elliott", "Chavez", "Sims", "Austin", "Peters", "Kelley",
			"Franklin", "Lawson",

			// the owner's own
			"Douglas", "Houiellebecq",

			// "borrowed" by http://www.finedictionary.com/Testificate.html
			"Testificate", "Restificate", "Festificate", "Gestificate", "Yestificate", "Twstificate", "Tsstificate",
			"Tdstificate", "Trstificate", "Teatificate", "Tewtificate", "Tedtificate", "Textificate", "Teztificate",
			"Teatificate", "Tesrificate", "Tesfificate", "Tesgificate", "Tesyificate", "Testuficate", "Testjficate",
			"Testkficate", "Testoficate", "Testidicate", "Testiricate", "Testigicate", "Testivicate", "Testicicate",
			"Testifucate", "Testifjcate", "Testifkcate", "Testifocate", "Testifixate", "Testifidate", "Testififate",
			"Testifivate", "Testificqte", "Testificwte", "Testificste", "Testificzte", "Testificare", "Testificafe",
			"Testificage", "Testificaye", "Testificatw", "Testificats", "Testificatd", "Testificatr");

	private List<String> streetTerms = createList(termDeclaration, termNorth, termMain, termSouth, termWest,
			termCentral, termEast);

	private List<String> streetPrefixes = createList("Mount", "Fort", "New", "Upper", "Lower", "Lake", "Ben", "Old",
			"Ole", "Saint");

	private List<String> streetStarts = createList("Charles", "York", "Spring", "Cove", "Fair", "Meadow", "Mill", "Elm",
			"Oak", "Willow", "Hans", "Win", "Salem", "Mans", "Beech", "Layne", "Wood", "Crest", "Knox", "Ross", "Day",
			"Night", "Wes", "Sharon", "Ash", "Maple", "Quaker", "Iron", "Deer", "North", "South", "East", "West",
			"Royal", "Hart", "Dan", "Eagle", "Blan", "Haven", "Yellow", "Ferry", "Green", "White", "Linden", "Ox",
			"May", "Harvey", "Wins", "Stone", "High", "Plain", "Rose", "King", "Palm", "Kent", "Grand", "Owen",
			"Circle", "Cleve", "Bank", "Farming", "Rock", "Hunts", "Beach", "Bran", "River", "Blooming", "Harris",
			"Center", "Wolf", "Lion", "Middle", "Jack", "Mil", "Monk", "Park", "Indian", "Bruns", "Ridge", "Paines",
			"Ports", "San", "Moor", "Nelson", "Clay", "Sand", "Gold", "Mud", "Nor", "Walt", "Church", "Mudd", "Mac",
			"Mace", "Ogden", "Worthing", "Pitts", "Gar", "Hank", "Abby", "Max", "Alex", "Beth", "John", "Jon", "Low",
			"Lan", "Perry", "Mont", "Hearth", "Land", "Cherry", "Lime", "Orange", "Spartan", "Pine", "Child", "Granite",
			"Amber", "Ruby", "Mon", "Transyl", "Adams", "Hove", "Sussex", "Hoddle", "Peach", "Apple", "Phil", "Madi",
			"Wall", "Fleet", "Jane", "Finch", "Brook", "Ham", "Liver", "Worc", "Fil", "Man");

	/**
	 * Street names added after worlds already existed: used whole ("Cara Samara Avenue"), and picked by a
	 * separate roll in {@link #generateWestEastStreetOdonym} so the rest of a world's streets keep their names.
	 */
	private List<String> streetNamesAdded = createList("Sable", "SableDnah", "Cara", "Cara Samara", "Ruth", "Bil");

	private List<String> streetEnds = createList("grove", "ville", "town", "ship", "view", "bank", "bridge", "dell",
			"mount", "stead", "beach", "opolis", "way", "caster", "park", "brook", "vale", "wich", "ton", "dam", "line",
			"field", "mont", "more", "moore", "side", "bay", "ford", "vania", "hunt", "crest", "palm", "shire", "worth",
			"croft", "lawn", "mill", "burgh", "moor", "haven", "hart", "port", "dale", "ing", "willow", "vue", "ill",
			"towne", "ridge", "meadow", "mead", "slade", "tree", "son", "lyn", "pool", "hattan");

	private List<String> streetSuffixes = createList("Street", "Avenue", "Road", "Lane", "Way", "Pass", "Trail",
			"Court", "Route", "Boulevard", "Grade", "Ridge", "Parkway", "Promenade", "Bypass", "Quay", "Motorway",
			"Vale", "Grove", "Gardens", "Fairway", "Bend", "Heights", "View", "Place", "Plaza", "Hill", "Pike", "Alley",
			"Gate", "Knoll", "Mews", "Terrace", "Cove");

	private List<String> fossilPrefixes = createList("Archea", "Amphel", "Belo", "Bronto", "Camel", "Carno", "Dein",
			"Dino", "Eoabel", "Eshano", "Fuku", "Futaba", "Gala", "Glypto", "Hadro", "Hesper", "Iguano", "Ichthyo",
			"Jinta", "Jurave", "Kentro", "Krito", "Labo", "Lepto", "Majun", "Melan", "Nano", "Ningy", "Omni", "Othni",
			"Pachy", "Parro", "Quaesit", "Qantas", "Rinch", "Rug", "Shamo", "Sauro", "Tachi", "Tyranno", "Tro", "Utah",
			"Ultra", "Vari", "Veloci", "Wakino", "Wintono", "Xeno", "Xuwu", "Yang", "Yul", "Zana", "Zephyro");

//	private List<String> fossilMiddles = createList(
//			"cera", "ingo", "oro", "uan", "ara", "cephal", "saur", "pose", "tarso"
//			);

	private List<String> fossilSuffixes = createList("osaurus", "raptor", "utitan", "tops", "ornis", "mimus", "odon",
			"otia", "ellia", "onychus", "enator", "opteryx", "ocania", "oid", "enia", "ops", "elurus", "utitan", "long",
			"noid");

	private List<String> createList(String... items) {
		return new ArrayList<>(Arrays.asList(items));
	}

	private String getName(List<String> values, Random random, String value) {
		if (values == null || values.size() == 0)
			return value;
		else
			return getName(values, random.nextInt(values.size()), value);
	}

	private String getName(List<String> values, Odds odds, String value) {
		if (values == null || values.size() == 0)
			return value;
		else
			return getName(values, odds.getRandomInt(values.size()), value);
	}

	private String getName(List<String> values, int index, String value) {
		if (values == null || values.size() == 0 || index < 0 || index >= values.size())
			return value;
		else
			return values.get(index);
	}

	private static final String termDeclaration = "These strings represents cardinal prefixes and central roads";
	private static final String termNorth = "North";
	private static final String termMain = "Main";
	private static final String termSouth = "South";

	private static final String termWest = "West";
	private static final String termCentral = "Central";
	private static final String termEast = "East";

	private String getTerm(int index, String value) {
		if (streetTerms.size() > index)
			return streetTerms.get(index);
		else
			return value;
	}

	private String getNorth() {
		return getTerm(1, termNorth);
	}

	private String getMain() {
		return getTerm(2, termMain);
	}

	private String getSouth() {
		return getTerm(3, termSouth);
	}

	private String getWest() {
		return getTerm(4, termWest);
	}

	private String getCentral() {
		return getTerm(5, termCentral);
	}

	private String getEast() {
		return getTerm(6, termEast);
	}

}
