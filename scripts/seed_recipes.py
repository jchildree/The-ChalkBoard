"""
Scrape ~30 recipes from 5 public sources and write recipes_seed.json.
Run once; output is committed. Not invoked at build time.

Usage:
  pip install requests beautifulsoup4
  python scripts/seed_recipes.py
"""

import json
import re
import sys
from pathlib import Path

import requests
from bs4 import BeautifulSoup

ALLERGEN_KEYWORDS = {
    "egg": ["egg", "eggs", "yolk"],
    "dairy": ["milk", "butter", "cream", "cheese", "yogurt", "whey", "lactose"],
    "gluten": ["flour", "wheat", "bread", "pasta", "spaghetti", "noodle", "barley", "rye", "oat"],
    "peanut": ["peanut", "peanuts", "peanut butter"],
    "fish": ["salmon", "tuna", "cod", "tilapia", "halibut", "sardine", "anchovy", "fish sauce"],
    "shellfish": ["shrimp", "crab", "lobster", "clam", "oyster", "mussel", "scallop"],
    "soy": ["soy", "tofu", "tempeh", "edamame", "miso"],
    "tree nut": ["almond", "cashew", "walnut", "pecan", "pistachio", "hazelnut", "macadamia"],
}

OUT_PATH = Path(__file__).parent.parent / "android" / "app" / "src" / "main" / "assets" / "recipes_seed.json"

SESSION = requests.Session()
SESSION.headers["User-Agent"] = "Mozilla/5.0 (compatible; ChalkboardSeed/1.0)"

TIMEOUT = 10


def infer_allergens(ingredients: list[str]) -> list[str]:
    text = " ".join(ingredients).lower()
    found = []
    for allergen, keywords in ALLERGEN_KEYWORDS.items():
        if any(kw in text for kw in keywords):
            found.append(allergen)
    return found


def slug(source_key: str, title: str) -> str:
    clean = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    return f"seed-{source_key}-{clean[:40]}"


def get(url: str) -> BeautifulSoup | None:
    try:
        r = SESSION.get(url, timeout=TIMEOUT)
        r.raise_for_status()
        return BeautifulSoup(r.text, "html.parser")
    except Exception as e:
        print(f"  SKIP {url}: {e}", file=sys.stderr)
        return None


def make_recipe(source_key: str, title: str, description: str, minutes: int,
                ingredients: list[str], steps: list[str], cuisine: str,
                protein: str, cook_source: str) -> dict | None:
    ingredients = [i.strip() for i in ingredients if i.strip()]
    steps = [s.strip() for s in steps if s.strip()]
    if not ingredients or not steps:
        return None
    return {
        "id": slug(source_key, title),
        "title": title,
        "description": description,
        "minutes": minutes,
        "ingredients": ingredients,
        "steps": steps,
        "allergens": infer_allergens(ingredients),
        "cuisine": cuisine,
        "protein": protein,
        "cookSource": cook_source,
        "parsed": None,
        "isCommunity": True,
        "updatedTs": 0,
        "deleted": False,
        "rowVersion": 0,
    }


# --- Source 1: bonmot.ca HTML recipe list ---

def scrape_bonmot(limit: int = 7) -> list[dict]:
    print("Scraping bonmot.ca...")
    index = get("https://bonmot.ca/~daniel/Recipes/")
    if not index:
        return []
    links = [
        a["href"] for a in index.find_all("a", href=True)
        if a["href"].endswith(".html") and "/" not in a["href"]
    ]
    results = []
    for href in links[:limit]:
        page = get(f"https://bonmot.ca/~daniel/Recipes/{href}")
        if not page:
            continue
        title_tag = page.find("h1") or page.find("h2")
        title = title_tag.get_text(strip=True) if title_tag else href.replace(".html", "").replace("-", " ").title()
        ing_header = page.find(lambda t: t.name in ("h2", "h3") and "ingredient" in t.get_text().lower())
        ingredients = []
        if ing_header:
            ul = ing_header.find_next("ul")
            if ul:
                ingredients = [li.get_text(strip=True) for li in ul.find_all("li")]
        inst_header = page.find(lambda t: t.name in ("h2", "h3") and
                                ("instruction" in t.get_text().lower() or "direction" in t.get_text().lower() or "method" in t.get_text().lower()))
        steps = []
        if inst_header:
            ol = inst_header.find_next("ol")
            if ol:
                steps = [li.get_text(strip=True) for li in ol.find_all("li")]
            else:
                for p in inst_header.find_next_siblings("p"):
                    steps.append(p.get_text(strip=True))
        r = make_recipe("bonmot", title, "", 30, ingredients, steps, "American", "none", "bonmot.ca")
        if r:
            results.append(r)
            print(f"  + {title}")
    return results


# --- Source 2: mgw.dumatics.com ---

def scrape_mgw(limit: int = 7) -> list[dict]:
    print("Scraping mgw.dumatics.com...")
    index = get("https://mgw.dumatics.com/a_diabetics_journal/")
    if not index:
        return []
    links = list({
        a["href"] for a in index.find_all("a", href=True)
        if "recipe" in a["href"].lower() or "recipe" in a.get_text().lower()
    })
    results = []
    for href in links[:limit]:
        url = href if href.startswith("http") else f"https://mgw.dumatics.com{href}"
        page = get(url)
        if not page:
            continue
        title_tag = page.find("h1") or page.find("h2")
        title = title_tag.get_text(strip=True) if title_tag else "Recipe"
        ingredients = [li.get_text(strip=True) for li in page.find_all("li")]
        steps = [p.get_text(strip=True) for p in page.find_all("p") if len(p.get_text(strip=True)) > 30]
        r = make_recipe("mgw", title, "", 30, ingredients[:20], steps[:10], "American", "none", "mgw.dumatics.com")
        if r:
            results.append(r)
            print(f"  + {title}")
    return results


# --- Source 3: net-mist cooking book ---

def scrape_netmist(limit: int = 7) -> list[dict]:
    print("Scraping net-mist-cooking-book.netlify.app...")
    index = get("https://net-mist-cooking-book.netlify.app/")
    if not index:
        return []
    links = [
        a["href"] for a in index.find_all("a", href=True)
        if a["href"] not in ("/", "") and not a["href"].startswith("http")
    ]
    results = []
    for href in links[:limit]:
        url = f"https://net-mist-cooking-book.netlify.app{href}"
        page = get(url)
        if not page:
            continue
        title_tag = page.find("h1")
        title = title_tag.get_text(strip=True) if title_tag else href.strip("/").replace("-", " ").title()
        ingredients = [li.get_text(strip=True) for li in page.find_all("li")]
        steps = [p.get_text(strip=True) for p in page.find_all("p") if len(p.get_text(strip=True)) > 20]
        r = make_recipe("netmist", title, "", 25, ingredients[:20], steps[:10], "International", "none", "net-mist-cooking-book.netlify.app")
        if r:
            results.append(r)
            print(f"  + {title}")
    return results


# --- Source 4: nicholaswilde.io CookLang ---

COOKLANG_INGREDIENT_RE = re.compile(r"@([^{@#~\n]+?)(?:\{([^}]*)\})?(?=\s|$|,|\.)")
COOKLANG_STEP_SPLIT_RE = re.compile(r"@[^{]*\{[^}]*\}|@\w+|#[^{]*\{[^}]*\}|#\w+|~[^{]*\{[^}]*\}|~\w+")


def parse_cooklang(text: str) -> tuple[list[str], list[str]]:
    ingredients = []
    steps = []
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("--") or line.startswith(">>"):
            continue
        for m in COOKLANG_INGREDIENT_RE.finditer(line):
            name = m.group(1).strip()
            qty = m.group(2).strip() if m.group(2) else ""
            ingredients.append(f"{qty} {name}".strip() if qty else name)
        readable = COOKLANG_STEP_SPLIT_RE.sub(lambda m: m.group(0).lstrip("@#~").split("{")[0].strip(), line)
        readable = re.sub(r"\s+", " ", readable).strip()
        if readable:
            steps.append(readable)
    return list(dict.fromkeys(ingredients)), steps


def scrape_nicholaswilde(limit: int = 7) -> list[dict]:
    print("Scraping nicholaswilde.io/recipes...")
    index = get("https://nicholaswilde.io/recipes/")
    if not index:
        return []
    links = [
        a["href"] for a in index.find_all("a", href=True)
        if "/recipes/" in a["href"] and a["href"] != "/recipes/"
    ]
    results = []
    for href in links[:limit]:
        url = href if href.startswith("http") else f"https://nicholaswilde.io{href}"
        page = get(url)
        if not page:
            continue
        title_tag = page.find("h1")
        title = title_tag.get_text(strip=True) if title_tag else href.rstrip("/").split("/")[-1].replace("-", " ").title()
        raw_text = page.get_text(separator="\n")
        ingredients, steps = parse_cooklang(raw_text)
        if not ingredients:
            code = page.find("code")
            if code:
                ingredients, steps = parse_cooklang(code.get_text())
        r = make_recipe("nicholaswilde", title, "", 30, ingredients, steps, "International", "none", "nicholaswilde.io")
        if r:
            results.append(r)
            print(f"  + {title}")
    return results


# --- Fallback hardcoded recipes (guarantees >= 20 total if scraping fails) ---

FALLBACK_RECIPES = [
    make_recipe("fallback", "Classic Tomato Pasta", "Simple weeknight pasta.", 20,
                ["400g spaghetti", "2 cans crushed tomatoes", "4 cloves garlic", "2 tbsp olive oil", "salt", "pepper", "fresh basil"],
                ["Cook spaghetti according to package directions.", "Saute garlic in olive oil until fragrant.", "Add tomatoes and simmer 10 minutes.", "Toss pasta with sauce and basil."],
                "Italian", "none", "fallback"),
    make_recipe("fallback", "Scrambled Eggs", "Soft creamy eggs.", 10,
                ["4 eggs", "2 tbsp butter", "2 tbsp milk", "salt", "pepper"],
                ["Whisk eggs with milk, salt, and pepper.", "Melt butter in pan over low heat.", "Add egg mixture and stir gently until just set."],
                "American", "egg", "fallback"),
    make_recipe("fallback", "Chicken Stir Fry", "Quick weeknight stir fry.", 25,
                ["500g chicken breast", "2 cups broccoli", "1 bell pepper", "3 tbsp soy sauce", "1 tbsp sesame oil", "2 cloves garlic", "1 tsp ginger", "rice for serving"],
                ["Slice chicken into thin strips.", "Heat oil in wok over high heat.", "Stir fry chicken until cooked through.", "Add vegetables and stir fry 3 minutes.", "Add soy sauce, garlic, and ginger. Toss and serve over rice."],
                "Asian", "chicken", "fallback"),
    make_recipe("fallback", "Oatmeal with Berries", "Healthy breakfast bowl.", 10,
                ["1 cup rolled oats", "2 cups water", "1/2 cup mixed berries", "1 tbsp honey", "pinch of salt"],
                ["Bring water and salt to a boil.", "Add oats and cook 5 minutes stirring occasionally.", "Top with berries and drizzle with honey."],
                "American", "none", "fallback"),
    make_recipe("fallback", "Black Bean Tacos", "Vegetarian tacos.", 20,
                ["1 can black beans", "8 corn tortillas", "1 avocado", "1/2 cup salsa", "1 lime", "cumin", "garlic powder", "salt"],
                ["Drain and rinse beans. Season with cumin, garlic powder, and salt.", "Warm tortillas in a dry skillet.", "Mash avocado with lime juice.", "Fill tortillas with beans, avocado, and salsa."],
                "Mexican", "none", "fallback"),
    make_recipe("fallback", "Greek Salad", "Fresh Mediterranean salad.", 10,
                ["1 cucumber", "2 tomatoes", "1/2 red onion", "100g feta cheese", "kalamata olives", "2 tbsp olive oil", "1 tbsp red wine vinegar", "dried oregano", "salt", "pepper"],
                ["Chop cucumber, tomatoes, and red onion.", "Combine in bowl with olives and feta.", "Drizzle with olive oil and vinegar. Season with oregano, salt, and pepper."],
                "Greek", "dairy", "fallback"),
    make_recipe("fallback", "Banana Smoothie", "Quick energizing smoothie.", 5,
                ["2 bananas", "1 cup milk", "1/2 cup yogurt", "1 tbsp honey", "ice"],
                ["Combine all ingredients in blender.", "Blend until smooth.", "Serve immediately."],
                "American", "dairy", "fallback"),
    make_recipe("fallback", "Lentil Soup", "Hearty vegetarian soup.", 40,
                ["2 cups red lentils", "1 onion", "3 cloves garlic", "2 carrots", "1 can diced tomatoes", "4 cups vegetable broth", "1 tsp cumin", "1 tsp turmeric", "salt", "pepper", "lemon juice"],
                ["Saute onion and garlic until soft.", "Add carrots and cook 3 minutes.", "Add lentils, tomatoes, broth, and spices.", "Simmer 25 minutes until lentils are tender.", "Finish with lemon juice."],
                "Mediterranean", "none", "fallback"),
    make_recipe("fallback", "Pancakes", "Fluffy weekend pancakes.", 20,
                ["2 cups flour", "2 tbsp sugar", "2 tsp baking powder", "1/2 tsp salt", "2 eggs", "1.5 cups milk", "3 tbsp melted butter"],
                ["Whisk dry ingredients together.", "Mix wet ingredients separately.", "Combine wet and dry until just mixed.", "Cook on greased skillet over medium heat until bubbles form, then flip."],
                "American", "egg", "fallback"),
    make_recipe("fallback", "Roasted Vegetables", "Simple sheet pan side.", 35,
                ["2 zucchini", "1 bell pepper", "1 red onion", "2 cups cherry tomatoes", "3 tbsp olive oil", "salt", "pepper", "dried thyme"],
                ["Preheat oven to 425F.", "Chop vegetables into uniform pieces.", "Toss with olive oil, salt, pepper, and thyme.", "Roast 25 minutes until caramelized."],
                "Mediterranean", "none", "fallback"),
    make_recipe("fallback", "Fried Rice", "Classic fried rice.", 20,
                ["3 cups cooked rice (day-old)", "2 eggs", "1 cup frozen peas and carrots", "3 tbsp soy sauce", "2 tbsp sesame oil", "2 green onions", "2 cloves garlic"],
                ["Heat oil in wok over high heat.", "Scramble eggs and set aside.", "Stir fry garlic and vegetables 2 minutes.", "Add rice and stir fry until crispy.", "Add soy sauce, eggs, and green onions."],
                "Asian", "egg", "fallback"),
    make_recipe("fallback", "Guacamole", "Classic avocado dip.", 10,
                ["3 avocados", "1 lime", "1/2 red onion", "1 jalapeno", "2 tbsp cilantro", "salt"],
                ["Mash avocados in a bowl.", "Finely dice onion, jalapeno, and cilantro.", "Mix everything together with lime juice and salt."],
                "Mexican", "none", "fallback"),
    make_recipe("fallback", "Baked Salmon", "Simple healthy salmon.", 25,
                ["4 salmon fillets", "2 tbsp olive oil", "2 cloves garlic", "1 lemon", "salt", "pepper", "dill"],
                ["Preheat oven to 400F.", "Place salmon on baking sheet. Drizzle with olive oil.", "Season with garlic, salt, pepper, and dill.", "Bake 15 minutes until flaky. Serve with lemon."],
                "American", "salmon", "fallback"),
    make_recipe("fallback", "Caprese Salad", "Italian tomato and mozzarella.", 10,
                ["3 large tomatoes", "200g fresh mozzarella", "fresh basil", "3 tbsp olive oil", "balsamic glaze", "salt", "pepper"],
                ["Slice tomatoes and mozzarella into rounds.", "Alternate slices on a plate.", "Tuck basil leaves between slices.", "Drizzle with olive oil and balsamic. Season with salt and pepper."],
                "Italian", "dairy", "fallback"),
    make_recipe("fallback", "Chicken Soup", "Classic comfort soup.", 45,
                ["1 whole chicken or 4 thighs", "3 carrots", "3 celery stalks", "1 onion", "4 cloves garlic", "8 cups water", "salt", "pepper", "parsley", "egg noodles"],
                ["Place chicken and water in pot. Bring to boil.", "Add vegetables and simmer 30 minutes.", "Remove chicken, shred, and return to pot.", "Add noodles and cook until tender. Season with salt and pepper."],
                "American", "chicken", "fallback"),
]


def main():
    all_recipes: list[dict] = []
    seen_ids: set[str] = set()

    def add(recipes):
        for r in recipes:
            if r and r["id"] not in seen_ids:
                seen_ids.add(r["id"])
                all_recipes.append(r)

    add(scrape_bonmot(7))
    add(scrape_mgw(7))
    add(scrape_netmist(7))
    add(scrape_nicholaswilde(7))

    if len(all_recipes) < 20:
        print(f"Only {len(all_recipes)} scraped; padding with fallback recipes.", file=sys.stderr)
        add(r for r in FALLBACK_RECIPES if r)

    print(f"\nTotal recipes: {len(all_recipes)}")
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    OUT_PATH.write_text(json.dumps(all_recipes, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"Written to {OUT_PATH}")

    if len(all_recipes) < 20:
        print("ERROR: fewer than 20 recipes produced.", file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main()
