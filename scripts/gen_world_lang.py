#!/usr/bin/env python3
"""
The English reference for the world's own text: data/cityworld/cityworld/language/en_us.json.

A world is written in ONE language (naming.language, or the language its maker's game was in): its signs, its street,
place, people's and shop names. Each language is one file beside this one (zh_cn.json, es_es.json, ...) with `words`
(fixed words and patterns) and `lists` (what names are put together from). This script writes the English of every
word the code asks for, with the key it asks by, so a translator has the whole list in one place; the game never
reads en_us.json as a language (English is the text in the code), only as that list: the self-test fails a language
file that has a word this list lacks (a misspelt key says nothing in game), and fails this list where a sign's key is
not the one the code makes from its English.

    scripts/gen_world_lang.py            write en_us.json, then say what each language file lacks
    scripts/gen_world_lang.py --check    fail if en_us.json is out of date

A sign's key is made from its English line (Support/WorldText.slug): lower case, every run of other characters one
underscore, a run of digits `n`. So a NEW fixed sign line needs no code: add its English to SIGNS below.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / "src/main/resources/data/cityworld/cityworld/language"


def slug(english):
    return re.sub(r"[^a-z0-9]+", "_", english.strip().lower()).strip("_")


def phrase_key(group, english):
    """WorldText.phrase: the first run of digits is the place {n}."""
    m = re.search(r"\d+", english)
    if not m:
        return group + "." + slug(english), english
    return (group + "." + slug(english[:m.start()] + " n " + english[m.end():]),
            english[:m.start()] + "{n}" + english[m.end():])


# Patterns the code fills in. {given} {surname} {n} {direction} {prefix} {name} {suffix}; a "|" parts a sign's lines.
FORMATS = {
    "format.person": "{given} {surname}",
    "format.doctor": "Dr. {surname}",
    "format.ordinal": "{n}",
    "format.street.numbered": "{direction}|{name}|{suffix}",
    "format.street.named": "{direction} {prefix}|{name}|{suffix}",
    "street.numbered": "Street",
}

# Words a language gives only where it needs them: listed so the game knows the key, never reported as missing.
# format.ordinal.<n> is a street number written its own way (French "1re"; any number, not only these).
OPTIONAL = {
    "format.ordinal.1": "1st",
    "format.ordinal.2": "2nd",
    "format.ordinal.3": "3rd",
}

# Every fixed line a sign can carry, as the code writes it.
SIGNS = [
    # streets, roads and towns
    "Welcome to", "Thanks for", "visiting", "STOP", "DEAD END", "SPEED LIMIT", "HIGHWAY", "END", "END OF",
    # the subway and the railways
    "SUBWAY", "Subway", "Station", "\u2193 platforms", "Platform 3", "INTERCHANGE", "terminus", "to",
    "north - south", "east - west", "line below", "Level crossing", "Look out", "for trains",
    # buildings
    "FOR SALE", "TO LET", "enquire within", "Entrance", "Shopping", "Car Park", "Public", "Pay & Display", "Customer", "Parking",
    "The Zoo", "Biodome", "Jungle", "Swamp", "Flower Forest", "Pale Garden", "Cave", "The End", "Nether",
    "Dept.", "A & E", "Radiology", "Maternity", "Outpatients", "Pharmacy", "Cardiology", "Pathology",
    "Physiotherapy", "Oncology", "Paediatrics",
    "Tyrant lizard", "Thunder lizard", "Horned face", "Mammoth",
    "Turtles", "Polar Bears", "Parrots", "Pandas", "Goats", "Frogs", "Foxes", "Camels", "Bees", "Axolotls",
    # under the ground
    "VAULT", "LIFT", "SUB-LEVEL", "Est. 1870",
    # Cobblemon
    "Pok\u00e9mon Gym", "Pok\u00e9mon", "Center", "Fire", "Water", "Grass", "Electric", "Rock", "Ice", "Psychic", "Fighting",
]

# What a shop sells: the word on its sign and in its name.
TRADES = ["Newsagent", "Greengrocer", "Fishmonger", "Butcher", "Apothecary", "Bookshop", "Map seller", "Fletcher",
          "Builder's merchant", "Armourer", "Ironmonger", "Weaponsmith", "Cobbler", "Draper", "Pok\u00e9 Mart"]

# A building kind's name from data (cityworld:building); {place} is the district's name.
BUILDINGS = ["{place} Temple", "{place} Synagogue", "{place} Police Station", "{place} Mosque", "{place} Fire Station",
             "{place} Church"]

# What the chat and the map call a landmark the world announces.
LANDMARKS = ["Bunker", "Campground", "Flying Saucer", "Mine Entrance", "Hot Air Balloon", "Hot Air Balloon, Landed",
             "Shack", "Vault 12", "Vault road 12", "Oil Platform", "Castle", "Radio Tower", "Farmyard Well", "Fish Pond"]

ITEMS = ["Bandage"]

BOOK = {
    "book.behind_the_water.title": "Behind the Water",
    "book.behind_the_water.author": "the Riverbank Kids",
    "book.behind_the_water.page_1": "If you are reading this, you looked where nobody ever looks: behind the falls. "
                                    "That makes you one of us.",
    "book.behind_the_water.page_2": "We hid what we found down here, where the river sings. Take it. You earned it. "
                                    "Just never tell the grown-ups where the water is hollow.",
    "book.behind_the_water.page_3": "Cross our hearts: we never give up, and we never leave a friend behind.\n\n"
                                    "- the Riverbank Kids",
}

# The lists a language may give, and what each is for. English keeps its own, which are the world settings' `naming`
# lists (CURSEFORGE-CONFIGURATION.md), so none is written here. A list that is there and EMPTY means "none of these".
LISTS = {
    "villagerGivenNames": "people's given names",
    "villagerSurnames": "people's family names",
    "professionNames": "family names by profession, as \"librarian:Page\"",
    "streetTerms": "seven entries: a note for yourself, then North, Main, South, West, Central, East",
    "streetPrefixes": "words before a street's name (Mount, Fort); empty for none",
    "streetStarts": "street names, or their first halves",
    "streetNamesAdded": "more whole street names",
    "streetEnds": "second halves joined to a start (Ridge + wood); empty to use the starts whole",
    "streetSuffixes": "Street, Road, Avenue...; the first is the central street's",
    "placeNames": "whole district and town names",
    "placeStarts": "first halves of made-up place names",
    "placeEnds": "second halves of made-up place names",
    "fossilPrefixes": "first halves of a museum skeleton's name",
    "fossilSuffixes": "second halves of a museum skeleton's name",
    "shopPatterns": "a shop's name: {surname} {adjective} {trade}, a | where the sign's two lines part",
    "shopAdjectives": "words for {adjective}",
    "mallNames": "whole names of shopping malls; {place} is a name from placeNames",
    "mallShops.<kind>": "whole names of a mall's shops of one kind ({surname} allowed): music, florist, fashion, hardware, "
                        "grocer, bakery, cafe, books, toys, pets, jeweller, electronics, sports, pharmacy, furniture, gifts, "
                        "art, department, pokemart, food",
    "mineNames": "whole names of mines, a | where the sign's two lines part",
    "hospitalNames": "whole names of hospitals, a | where the sign's two lines part",
    "buildingNames.<kind>": "what a building's name sign says, by kind of building (see BUILDING_NAMES): each entry a "
                            "whole name with places to fill, {place} {city} {street} {streetname} {surname} {surname2} "
                            "{given} {tree} {adjective} {quarter} {coined} {trade} {goods} {floors} {shops} {n} {year}",
    "buildingTaglines.<kind>": "the small second line under some names, by kind; the same places",
    "deskPlates.<kind>": "what the little name plate on a desk says: reception, executive (the bosses' floor), mayor, judge, teacher, "
                         "school, court, city_hall, library (the offices of each), office (a "
                         "room of one's own); {given} and {surname}, a line break before the small second line",
    "buildingGoods.<trade>": "words for {goods}: what a shop of a trade calls its wares on its sign (Butcher: Meats)",
    "buildingTenants": "the firms on the plate by an office building's door; the same places",
    "buildingTrees": "words for {tree}: trees and plants a building is named after",
    "buildingAdjectives": "words for {adjective} (Royal, Grand)",
    "buildingQuarters": "words for {quarter}, set before a place (East, Upper, Old)",
    "coinedNames": "whole invented company names for {coined}: none may be a real firm's",
}

# ---------------------------------------------------------------------------------------------------------------
# The names on buildings (Support/BuildingNames, 8.2). Unlike the lists above these ARE written into en_us.json:
# the game reads the English ones from it, so a datapack's own language/en_us.json can replace a list, and a
# look's own names go beside them as "look/<look>/buildingNames.<kind>". A translator gives the same list keys in
# their language's file; where a language has none the English pattern is filled with that language's names.
#
# Places: {place} the district, {city} the city, {street} the street the building fronts as its signs word it
# ("East Ridgewood Avenue"), {streetname} a named street's bare name ("Ridgewood": English worlds only, the entry is
# passed over elsewhere), {surname} {surname2} {given} people's names, {tree} {adjective} {quarter} from the lists
# below, {coined} an invented company, {trade} what a shop is and {goods} what it calls its wares, {floors} the
# building's own floors, {shops} the shops in it, {n} a number from 2 to 198, {year} 1790 to 1989, {station} the name of a
# subway station (the road it stands on: only for the kind subway).
# No two buildings of four by four blocks of the city are given one name (Support/BuildingNames), so a kind wants
# plenty of entries: those with only {place} in them are soon used up.
BUILDING_NAMES = {
    "apartments": [
        "{streetname} Court", "{place} Heights", "{streetname} Mansions", "{place} Apartments",
        "{quarter} {place} Apartments", "{streetname} Lofts", "{place} Lofts", "{place} Residences",
        "{streetname} Place", "{quarter} {place} Flats", "{place} Towers", "{streetname} Terrace",
        "{place} Gardens", "{streetname} House", "{place} Court", "{quarter} {place} Court",
        "{streetname} Apartments", "{place} Mansions",
        "The {tree} Residences", "{tree} Court", "{tree} House", "{surname} House", "{surname} Court",
        "{surname} Mansions", "{n} {street}", "The {surname}", "{tree} Gardens", "{surname} Buildings",
        "{tree} Lodge", "{given} {surname} House", "{tree} View", "{surname} Place", "{adjective} Court",
        "The {adjective} Apartments", "{tree} Terrace", "{surname} Terrace", "{adjective} Mansions",
        "{tree} Tree Apartments", "{surname} Lodge", "The {tree}", "{tree} Heights", "{adjective} Heights",
        "{surname} Towers", "{tree} Park Flats", "{surname} Gardens",
    ],
    "offices": [
        "{place} Chambers", "{streetname} Chambers", "{place} Business Centre", "{streetname} Exchange",
        "{quarter} {place} Offices", "{place} Trust", "{place} Savings Bank", "{streetname} House",
        "{place} Exchange", "{streetname} Buildings", "{place} Assurance", "{quarter} {place} Chambers",
        "{place} Mutual", "{streetname} Court", "{place} Building Society", "{place} House",
        "{streetname} Business Centre", "{place} Bank",
        "{surname} & {surname2}", "{surname}, {surname2} & Co.", "{coined} Group", "{coined}", "{coined} Holdings",
        "{coined} House", "{surname} House", "{surname} Associates", "{coined} Systems", "{coined} Partners",
        "{surname} & Sons", "{coined} Insurance", "{surname} Brothers", "{coined} & {surname}",
        "The {surname} Building", "{coined} Logistics", "{coined} Mutual", "{surname} Partnership", "{n} {street}",
        "{coined} Corp", "{coined} Industries", "{coined} Bank", "{surname}'s Bank", "{surname} & {surname2} LLP",
        "{coined} Consulting", "{coined} Capital", "{surname} Chambers", "{adjective} Chambers",
        "{adjective} Assurance Co.", "{coined} Trading Co.", "{tree} House", "{coined} Digital",
    ],
    "tower": [
        "{place} Tower", "One {streetname} Plaza", "{place} Financial Centre", "{streetname} Tower",
        "{quarter} {place} Tower", "{place} Plaza", "{streetname} Centre", "{place} Trade Centre",
        "{place} Exchange Tower", "{quarter} {place} Plaza", "{streetname} Plaza", "{place} Centre",
        "{place} Point", "One {place} Square", "{streetname} Point", "{place} Spire", "{place} Gate",
        "{streetname} Heights",
        "{surname} Tower", "{coined} Tower", "{coined} Headquarters", "{coined} Corp Headquarters", "{coined} Plaza",
        "The {surname} Building", "{coined} Centre", "{coined} World Headquarters", "{n} {street}",
        "{coined} International", "{surname} Plaza", "{coined} Group", "{adjective} Tower", "{coined} House",
        "The {coined} Building", "{surname} & {surname2} Tower", "{tree} Tower", "{coined} Global",
    ],
    "vacant": [
        "To Let", "For Sale", "Offices To Let", "For Sale or To Let", "Premises To Let", "Lease Available",
        "Space To Let", "All Enquiries", "Units To Let", "Development Opportunity", "To Let: {floors} Floors",
        "Sold: {surname} Estates", "To Let: {surname} & {surname2}", "For Sale by {coined} Property",
        "Acquired by {coined}", "To Let: {coined} Estates",
    ],
    "shop": [
        "{surname}'s {goods}", "{given}'s {goods}", "{place} {goods}", "{surname} Bros. {goods}", "{tree} {goods}",
        "{adjective} {goods}", "{surname} & Sons {goods}", "The {adjective} {goods} Co.", "{surname} & Daughters",
        "{surname} & {surname2}", "{surname}'s", "{surname} & Sons", "{goods} of {place}", "{surname} {goods}",
        "{streetname} {goods}", "The {goods} Shop", "{quarter} {place} {goods}", "{goods} by {given}",
        "{given} & {surname}", "{goods} & More",
    ],
    "arcade": [
        "{place} Arcade", "{streetname} Arcade", "{place} Shopping Emporium", "{quarter} {place} Market Hall",
        "{place} Galleria", "{streetname} Market", "{place} Bazaar", "{place} Parade", "{streetname} Parade",
        "{place} Exchange", "{place} Market", "{streetname} Shopping Emporium", "{quarter} {place} Arcade",
        "{place} Shopping Centre", "{streetname} Galleria", "{place} Stores", "{streetname} Stores",
        "{place} Market Hall",
        "{surname}'s Department Store", "The {adjective} Arcade", "{surname} & {surname2} Stores",
        "{tree} Walk Shops", "The {tree} Centre", "{coined} Stores", "{surname}'s Emporium", "{adjective} Emporium",
        "{surname} Brothers Emporium", "The {adjective} Bazaar", "{tree} Court Shops", "{surname}'s Arcade",
    ],
    "cityhall": [
        "{place} City Hall", "{place} Town Hall", "{place} Civic Centre", "{place} Council Offices",
        "{place} Municipal Building", "{place} Guildhall", "{place} Borough Hall", "{quarter} {place} Town Hall",
        "{place} Council House", "City of {place} Offices", "{place} Council Chambers", "{place} Civic Hall",
        "{place} Mayor's Office", "{quarter} {place} Council Offices", "{streetname} Civic Centre",
        "{surname} Memorial Hall", "The {surname} Civic Centre", "{adjective} Hall", "{given} {surname} Hall",
    ],
    "courthouse": [
        "{place} Courthouse", "{place} Law Courts", "{place} County Court", "{place} Magistrates' Court",
        "{place} Hall of Justice", "{place} Crown Court", "{quarter} {place} Courthouse", "{place} District Court",
        "{place} Assizes", "{place} Justice Centre", "{place} Sessions House", "{place} Palace of Justice",
        "{streetname} Law Courts", "{quarter} {place} Law Courts", "{place} Tribunal House",
        "{surname} Courthouse", "The {surname} Justice Centre", "{adjective} Courts of Justice",
        "{given} {surname} Law Courts",
    ],
    "school": [
        "{place} School", "{place} High School", "{streetname} Primary School", "{place} Grammar School",
        "{place} College", "{place} Elementary School", "{streetname} School", "{quarter} {place} School",
        "{place} Technical College", "{place} Academy", "{place} Middle School", "{place} Community College",
        "{place} Boys' School", "{place} Girls' School", "{place} Infants' School", "{place} Night School",
        "{surname} Academy", "St. {given}'s School", "{surname} Memorial School", "{tree} Grove School",
        "The {surname} Institute", "{tree} Hill School", "{given} {surname} School", "{adjective} College",
        "{tree} Park Academy",
    ],
    "library": [
        "{place} Library", "{place} Central Library", "{place} Public Library", "{streetname} Library",
        "{place} Reading Rooms", "{place} Lending Library", "{quarter} {place} Library", "{place} Free Library",
        "{streetname} Reading Rooms", "{place} Municipal Library", "{place} Record Office", "{place} Archive",
        "{place} Library & Archive", "{place} Children's Library", "{place} Book Depository",
        "{surname} Library", "The {surname} Memorial Library", "{given} {surname} Library", "{surname} Athenaeum",
        "{adjective} Library", "{tree} Court Library",
    ],
    "museum": [
        "{place} Museum", "{place} Museum of Natural History", "{place} Museum of Science", "{place} Art Gallery",
        "{place} Museum & Gallery", "National Museum of {place}", "{quarter} {place} Museum",
        "{place} Museum of Antiquities", "{streetname} Gallery", "{place} Museum of Industry",
        "{place} Heritage Centre", "{place} Folk Museum", "{place} Gallery of Modern Art", "{place} Maritime Museum",
        "{place} Museum of Transport",
        "{surname} Museum", "The {surname} Collection", "{surname} Gallery", "{given} {surname} Museum",
        "{surname} Institute", "{adjective} Museum", "The {adjective} Gallery",
    ],
    "factory": [
        "{place} Foundry", "{place} Mill", "{streetname} Works", "{place} Steel", "{place} Bottling Co.",
        "{place} Print Works", "{quarter} {place} Works", "{place} Brewery", "{streetname} Mill",
        "{place} Engineering", "{streetname} Foundry", "{place} Gasworks", "{place} Iron Co.",
        "{quarter} {place} Mill", "{place} Dye Works", "{streetname} Brewery", "{place} Motor Works",
        "{place} Tannery",
        "{surname} Ironworks", "{surname} & Sons Millwrights", "{coined} Works", "{surname} Engineering",
        "{coined} Manufacturing", "{surname} & {surname2} Castings", "{coined} Motors", "{surname} Brewery",
        "{coined} Chemicals", "{surname} Tool & Die", "{surname} Bros. Machinists", "{coined} Industries",
        "{tree} Mill", "{surname} Textiles", "{coined} Plastics", "{surname} Cannery", "{adjective} Foundry",
        "{surname} Boiler Works", "{coined} Electric", "{surname} Wire & Cable", "{adjective} Ironworks",
    ],
    "warehouse": [
        "{place} Storage", "{place} Cold Store", "{streetname} Warehouse", "{place} Bonded Warehouse",
        "{place} Self Storage", "{place} Depot", "{quarter} {place} Depot", "{streetname} Depot",
        "{place} Freight Terminal", "{streetname} Storage", "{place} Goods Yard", "{quarter} {place} Storage",
        "{place} Wharf", "{streetname} Wharf", "{place} Granary", "{place} Trading Estate",
        "{streetname} Trading Estate", "{place} Warehouse Co.",
        "{surname} Storage", "{coined} Logistics", "{surname} & Sons Haulage", "{coined} Freight",
        "{surname} Removals", "{coined} Distribution", "{surname} Wholesale", "{surname} Transport",
        "{coined} Cargo", "{surname} Shipping Co.", "Warehouse {n}", "{tree} Wharf", "{surname} Timber",
        "{adjective} Storage Co.", "{surname} & {surname2} Carriers", "{coined} Supply", "Unit {n}",
    ],
}

BUILDING_NAMES["subway"] = ["SUBWAY"]  # what is over a station's way in; which station it is stands under it
BUILDING_NAMES["railway"] = ["{station} Station"]  # over a railway station's door; its platforms have the place's name alone

BUILDING_TAGLINES = {
    "apartments": ["Luxury Apartments", "Apartments To Let", "Est. {year}", "Residents Only", "A {coined} Development",
                   "Private Residences", "Flats 1 to {n}", "No Vacancies", "Vacancies", "Furnished Flats",
                   "Managed by {surname} & {surname2}", "Deliveries At Rear"],
    "offices": ["Solicitors", "Chartered Accountants", "Est. {year}", "Insurance Brokers", "Architects", "Head Office",
                "Consulting Engineers", "Notaries", "Import & Export", "Shipping Agents", "Surveyors",
                "Offices To Let", "Financial Services", "Publishers", "Stockbrokers", "Patent Agents",
                "Estate Agents", "Founded {year}", "Reception"],
    "tower": ["Headquarters", "World Headquarters", "Est. {year}", "A {coined} Company", "International",
              "Offices To Let", "Reception", "{floors} Floors of Offices"],
    "vacant": ["{surname} & {surname2}, Agents", "Apply {surname} Estates", "{coined} Property", "Enquire Within",
               "All Enquiries {surname}", "Sole Agents: {surname}"],
    "shop": ["{trade}", "Est. {year}", "Fine Goods", "Open", "Purveyors of Quality", "Family Business",
             "Since {year}", "Open Daily"],
    "arcade": ["Shopping", "Open Daily", "Est. {year}", "{shops} Shops Under One Roof", "Fine Goods", "Shops & Cafes"],
    "cityhall": ["Est. {year}", "Council Chamber", "Registrar", "Public Entrance", "Mayor's Office"],
    "courthouse": ["Est. {year}", "Public Gallery", "Justice For All", "Court {n}"],
    "school": ["Est. {year}", "Founded {year}", "Knowledge Is Power", "Visitors Report To Office"],
    "library": ["Est. {year}", "Free To All", "Silence Please", "Reading Room", "Open To The Public"],
    "museum": ["Est. {year}", "Admission Free", "Exhibition Now Open", "Founded {year}", "Fossils & Antiquities"],
    "factory": ["Est. {year}", "Goods Inwards", "Makers Since {year}", "Works Entrance", "No Admittance",
                "Precision Engineers", "Trade Counter", "Gate {n}"],
    "warehouse": ["Est. {year}", "Goods Inwards", "Loading Bay", "Trade Only", "Units To Let", "Deliveries",
                  "24 Hours", "Bay {n}"],
    "subway": ["{station} Station"],
}

BUILDING_TENANTS = [
    "{surname} & {surname2}", "{coined} Ltd.", "Dr. {given} {surname}", "{surname} & Co.", "{coined} Design",
    "{surname} Dental Practice", "{coined} Travel", "{surname}, Notary", "{surname} Tailoring", "{coined} Records",
    "{surname} Accountants", "{coined} Press", "{surname} Detective Agency", "{coined} Insurance", "{surname} Dance School",
    "{coined} Recruitment", "{surname} & Sons, Tea Importers", "{coined} Pictures", "{surname}, Piano Teacher",
    "{coined} Research", "{surname} Opticians", "{place} Chess Club", "{place} Gazette", "{surname} Typing Bureau",
]

# {goods}, by the trade's English word as a key.
BUILDING_GOODS = {
    "Newsagent": ["News", "Newsagents", "News & Magazines", "Papers & Sweets"],
    "Greengrocer": ["Greengrocers", "Fruit & Veg", "Produce", "Greens"],
    "Fishmonger": ["Fishmongers", "Fish", "Fresh Fish", "Seafood"],
    "Butcher": ["Butchers", "Meats", "Fine Meats", "Butchery"],
    "Apothecary": ["Apothecary", "Remedies", "Chemists", "Potions"],
    "Bookshop": ["Books", "Bookshop", "Booksellers", "Rare Books"],
    "Map seller": ["Maps", "Maps & Charts", "Cartographers", "Atlases"],
    "Fletcher": ["Archery", "Fletchers", "Bows & Arrows"],
    "Builder's merchant": ["Building Supplies", "Builders' Merchants", "Stone & Tile", "Masonry"],
    "Armourer": ["Armoury", "Armourers", "Armour"],
    "Ironmonger": ["Ironmongers", "Hardware", "Tools", "Nails & Tools"],
    "Weaponsmith": ["Weaponsmiths", "Blades", "Swords", "Cutlery"],
    "Cobbler": ["Shoes", "Cobblers", "Boots", "Boots & Shoes"],
    "Draper": ["Drapers", "Fabrics", "Textiles", "Haberdashery"],
}

BUILDING_WORDS = {
    "buildingTrees": ["Oak", "Elm", "Cedar", "Maple", "Willow", "Birch", "Laurel", "Linden", "Chestnut", "Sycamore",
                      "Magnolia", "Hawthorn", "Juniper", "Aspen", "Rowan", "Poplar", "Beech", "Alder", "Hazel",
                      "Holly", "Ivy", "Lilac", "Orchard", "Rose", "Heather", "Bramble", "Cypress", "Mulberry",
                      "Myrtle", "Jasmine", "Walnut", "Larch"],
    "buildingAdjectives": ["Royal", "Grand", "Imperial", "Regent", "Crown", "Golden", "Silver", "Central", "Park",
                           "Victoria", "Albion", "Metropolitan", "Union", "Empire", "Sovereign", "Colonial",
                           "Majestic", "Premier", "Old", "Jubilee", "Liberty", "Phoenix", "Pioneer", "Beacon"],
    "buildingQuarters": ["East", "West", "North", "South", "Upper", "Lower", "Old", "New", "Great", "Little"],
}

# Invented company names: every start with every ending, less any that is (or is one letter from, or holds) a name
# on the deny list. The list is of well-known firms and of ordinary names and words the halves happen to make: it
# cannot be every company there is. Add to it whenever a made name turns out to be somebody's.
COINED_STARTS = ["Brax", "Kesl", "Orv", "Tavr", "Velm", "Quor", "Fenn", "Drav", "Ilum", "Ombr", "Halv", "Corv", "Synd",
                 "Altr", "Merr", "Norv", "Zant", "Varn", "Thal", "Yarr", "Pell", "Gant", "Rusk", "Wend", "Calv",
                 "Jorn", "Sarn", "Tolm", "Hesk", "Lorr", "Mald", "Vosk", "Arv", "Cand", "Elst"]
COINED_ENDS = ["ix", "ex", "on", "is", "ia", "eon", "ium", "ora", "ane", "elle", "ico", "ent", "ax", "or", "an", "us",
               "ara", "ova", "yne", "ell", "eck", "ith", "olt"]
COINED_DENY = """
adidas adobe airbus alcatel aldi alibaba allianz alphabet altria amazon amd american apple aramco armani asda asus
atari audi aviva axa baidu barclays bayer bentley boeing bosch bose bmw bp braun brother bulgari burberry cadbury
canon cargill carrefour cartier casio caterpillar chanel chevron chevrolet chrysler cisco citi citibank citigroup
citroen coca cola colgate compaq corona costco daewoo daimler danone dell deloitte diesel dior disney dodge dow
dropbox ducati dunlop dupont duracell ebay epson ericsson esso exxon facebook fanta fedex ferrari fiat firestone
ford fujitsu gap garmin gillette glaxo google gucci haribo heineken heinz hermes hertz hilton hitachi honda
honeywell hsbc huawei hyundai ibm ikea intel isuzu jaguar kawasaki kellogg kia kodak kraft lacoste lamborghini lego
lenovo levi lexus lidl lipton logitech loreal lufthansa maersk mars maserati mattel mazda mcdonalds mercedes merck
meta michelin microsoft mitsubishi mobil motorola nasa nestle netflix nike nikon nintendo nissan nivea nokia
novartis novell nvidia olympus omega opel oracle orange oreo pampers panasonic pepsi peugeot pfizer philips pirelli
pixar porsche prada puma qantas qualcomm rakuten renault ricoh roche rolex rolls royce samsung santander sanyo sega
seiko sharp shell siemens skoda sony spotify sprite starbucks subaru suzuki swatch target tesco tesla texaco tiffany
toshiba total toyota twitter uber unilever verizon versace visa vodafone volkswagen volvo walmart xerox yahoo
yamaha zara zurich accenture acer adecco aetna allstate amex anthem arm astra zeneca avon bacardi barilla basf bic
bing blackrock boots bridgestone budweiser cathay cigna comcast conoco continental corning cummins danaher denso
dyson eaton elf emerson enel eni equinor etsy expedia fidelity fuji gazprom glencore goodyear halliburton hasbro
hershey hess hormel humana infosys iveco kering kroger lindt linde lukoil macys magna marriott medtronic metlife
monsanto nomura nordea oakley oneok orkla paypal petronas prudential publix raytheon repsol rio tinto saab safeway
sainsbury salesforce sanofi sasol schneider shiseido sinopec sodexo stellantis stryker subway syngenta tata telenor
telia tencent thales tyson umbro unicef valero vivendi walgreens wendys whirlpool wipro xiaomi zalando zeiss zenith
lumia lumen altera axon synology halo omnicom vanta velcro kestrel corvus calvin orion norton pelican arvato belkin
candela elster ilumina illumina meridian quorn quorum tavor thalys varian vosko wendel yarra zantac braxton fennel
halifax halvorsen jordan mallard merrill ombra orville pellet ruskin sarnia synergy tolman moldova syndicate
corvette corvent velma thalia gantt elston arvin candia candor fenix mercian
orvis orvia orveon altrex altran altron altrus pella pellon candex corvel corvex corvia corvium syndax syndio merrick
merrell varonis sarnova tolmar heska lorex maldon avent arvest arvind kesla tavria velmex quora fennia fenner dravo
ilumix ombrelle braxia yaris vosker halvor norvax norvell pellico candid
""".split()


def one_from(a, b):
    """Whether two words are the same or one letter apart (a letter changed, added or dropped)."""
    if a == b:
        return True
    if abs(len(a) - len(b)) > 1:
        return False
    if len(a) == len(b):
        return sum(x != y for x, y in zip(a, b)) <= 1
    if len(a) > len(b):
        a, b = b, a
    return any(a == b[:i] + b[i + 1:] for i in range(len(b)))


def denied(name, deny=None):
    low = re.sub(r"[^a-z]", "", name.lower())
    return [d for d in (deny or COINED_DENY) if low == d or (len(d) >= 5 and (one_from(low, d) or d in low))]


def coined_names():
    return [s + e for s in COINED_STARTS for e in COINED_ENDS if s[-1] != e[0] and not denied(s + e)]


def building_lists():
    lists = {}
    for kind, names in BUILDING_NAMES.items():
        lists["buildingNames." + kind] = names
    for kind, lines in BUILDING_TAGLINES.items():
        lists["buildingTaglines." + kind] = lines
    for trade, goods in BUILDING_GOODS.items():
        lists["buildingGoods." + slug(trade)] = goods
    for kind, lines in DESK_PLATES.items():
        lists["deskPlates." + kind] = lines
    lists["buildingTenants"] = BUILDING_TENANTS
    lists.update(BUILDING_WORDS)
    lists["coinedNames"] = coined_names()
    return lists


# The little name plates on desks (Support/DeskPlates; owner, 2026-12-29: "a little "reception" name plate ... it can also
# power "CEO" "The boss" style ones in office"). A line break parts the small second line from the name. Two offices next to
# each other take entries that follow one another, so a list wants jokes and names mixed.
DESK_PLATES = {
    "reception": ["Reception"],
    "executive": ["CEO", "{given} {surname}\nDirector", "The Boss", "{given} {surname}\nChief Executive",
                  "{given} {surname}\nFinance Director", "The Buck Stops Here", "{given} {surname}\nPresident",
                  "Managing Director", "{given} {surname}\nVice President", "Big Cheese", "{given} {surname}\nPartner",
                  "Head Honcho", "{given} {surname}\nCompany Secretary", "The Real Boss", "{given} {surname}",
                  "{given} {surname}\nHead of Everything"],
    "office": ["{given} {surname}", "{given} {surname}\nManager", "Accounts", "{given} {surname}\nSales",
               "Human Resources", "{given} {surname}\nLegal", "{given} {surname}\nMarketing", "Payroll",
               "{given} {surname}\nAssistant Manager", "I.T. Support", "{surname}", "{given} {surname}\nAccounts",
               "Employee Of The Month", "{given} {surname}\nPurchasing", "{given} {surname}\nIn A Meeting", "Complaints"],
    # the desks of civic buildings (Support/CivicPlan): a mayor's and a judge's on the bench itself
    "mayor": ["The Mayor", "{given} {surname}\nMayor", "{given} {surname}\nLord Mayor", "Order! Order!"],
    "judge": ["The Judge", "Judge {surname}", "{given} {surname}\nMagistrate", "Order In Court"],
    "teacher": ["{given} {surname}\nMaths", "{given} {surname}\nHistory", "Science", "{given} {surname}\nGeography", "{given} {surname}\nArt", "Music", "{given} {surname}\nLanguages", "No Running"],
    "school": ["Head Teacher", "{given} {surname}\nHead Teacher", "School Office", "{given} {surname}\nDeputy Head", "School Nurse", "Caretaker", "Lost Property"],
    "court": ["Clerk Of The Court", "{given} {surname}\nBarrister", "Court Records", "{given} {surname}\nUsher", "Jury Office", "{given} {surname}\nProsecution", "{given} {surname}\nDefence"],
    "city_hall": ["Town Clerk", "{given} {surname}\nTown Clerk", "Planning", "{given} {surname}\nHousing", "Licences", "Parks And Gardens", "{given} {surname}\nHighways", "Council Tax", "Births And Marriages"],
    "library": ["Librarian", "{given} {surname}\nLibrarian", "Returns", "Quiet Please"],
}

BUILDING_PLACES = {"place", "city", "street", "streetname", "surname", "surname2", "given", "tree", "adjective",
                   "quarter", "coined", "trade", "goods", "floors", "shops", "n", "year", "station"}


def bad_building_lists(lists, where):
    """What is wrong with a file's building lists: a place the game does not fill, a company that is real."""
    wrong = []
    for key, entries in lists.items():
        base = key.split("/")[-1]
        if base.startswith(("buildingNames.", "buildingTaglines.")) or base == "buildingTenants":
            for entry in entries:
                for place in re.findall(r"\{([^}]*)\}", entry):
                    if place not in BUILDING_PLACES:
                        wrong.append("%s: %s: no such place as {%s} in \"%s\"" % (where, key, place, entry))
        if base.startswith("deskPlates."):
            for entry in entries:
                if entry.count("\n") > 1 or set(re.findall(r"\{([^}]*)\}", entry)) - {"given", "surname"}:
                    wrong.append("%s: %s: only {given} and {surname}, two lines at most: \"%s\"" % (where, key, entry))
        if base == "coinedNames":
            for entry in entries:
                hit = denied(entry)
                if hit:
                    wrong.append("%s: %s: \"%s\" is too near %s" % (where, key, entry, ", ".join(hit)))
    return wrong


def reference():
    words = dict(FORMATS)
    words.update(OPTIONAL)
    for group, lines in (("sign", SIGNS), ("trade", TRADES), ("landmark", LANDMARKS), ("item", ITEMS)):
        for english in lines:
            key, value = phrase_key(group, english)
            words.setdefault(key, value)
    for english in BUILDINGS:
        words.setdefault("building." + slug(english), english)
    words.update(BOOK)
    return {"name": "English", "words": words, "lists": building_lists()}


def main():
    made = json.dumps(reference(), ensure_ascii=False, indent=2) + "\n"
    path = FOLDER / "en_us.json"
    wrong = bad_building_lists(reference()["lists"], "en_us.json")
    for other in sorted(FOLDER.glob("*.json")):
        if other.name != "en_us.json":
            wrong += bad_building_lists(json.loads(other.read_text(encoding="utf-8")).get("lists", {}), other.name)
    for line in wrong:
        print(line)
    if "--check" in sys.argv:
        if not path.exists() or path.read_text(encoding="utf-8") != made:
            print("language/en_us.json is out of date: run scripts/gen_world_lang.py")
            sys.exit(1)
        if wrong:
            sys.exit(1)
        return
    path.write_text(made, encoding="utf-8")
    words = reference()["words"]
    print("en_us.json: %d words" % len(words))
    bad = 0
    for other in sorted(FOLDER.glob("*.json")):
        if other.name == "en_us.json":
            continue
        theirs = json.loads(other.read_text(encoding="utf-8"))
        have = theirs.get("words", {})
        missing = [k for k in words if k not in have and k not in OPTIONAL]
        unknown = [k for k in have if k not in words and not re.fullmatch(r"format\.ordinal\.\d+", k)]
        lists = theirs.get("lists", {})
        no_list = [k for k in LISTS if "<" not in k and k not in lists]
        no_list += [k for k in reference()["lists"] if "." in k and k not in lists]
        odd_list = [k for k in lists if k.split("/")[-1] not in LISTS
                    and not k.split("/")[-1].startswith(("mallShops.", "buildingNames.", "buildingTaglines.", "buildingGoods.",
                                                            "deskPlates."))]
        print("%s: %d of %d words, %d lists%s" % (other.name, len(words) - len(OPTIONAL) - len(missing),
                                                   len(words) - len(OPTIONAL), len(lists),
                                                   "" if not no_list else " (none for: " + ", ".join(no_list) + ")"))
        for k in missing:
            print("  missing: %s = %s" % (k, words[k].replace("\n", " ")[:70]))
        for k in unknown + odd_list:
            print("  NOT A KEY the code asks for: %s" % k)
        for k, v in have.items():
            if k in words:
                want, got = set(re.findall(r"\{[a-z]+\}", words[k])), set(re.findall(r"\{[a-z]+\}", v))
                if not got <= want and not k.startswith("format."):
                    print("  a place the English has not: %s = %s" % (k, v))
                    bad += 1
        bad += len(unknown) + len(odd_list)
    if bad or wrong:
        sys.exit(1)


if __name__ == "__main__":
    main()
