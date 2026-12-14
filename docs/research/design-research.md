# Gym and bodybuilding platform: database schema and research

Dec 11, 2026 · @Andres Silva

## Overview

The platform is a multi-gym system: each gym is a tenant, its staff manage clients, and every client's body, training and nutrition data sits in one shared PostgreSQL database.

Assumptions to confirm: PostgreSQL, UUID primary keys, metric units stored (kg, cm, kcal, g) with imperial shown on screen, and a `gym_id` on every tenant-owned row so one gym can never read another's data.

### Roles

| Role | Who | Main permissions |
| --- | --- | --- |
| platform\_admin | You, the software owner | Create gyms, manage subscriptions, support access to client data only with a logged reason |
| gym\_admin | Gym owner or manager | Manage staff, clients, plans, exercise library and reports for their own gym |
| trainer | Coach assigned to clients | Build programs and meal plans, record measurements, review progress for assigned clients |
| nutritionist | Optional diet specialist | Edit nutrition plans and targets, read body metrics |
| client | Gym member | Read their plan, log workouts, food, weight and photos, edit their own profile |

One person can hold different roles at different gyms (a trainer at one, a client at another), so roles live on a membership row linking a user to a gym, not on the user itself.

### Design principles

- Measurements are append-only time series: a new weigh-in is a new row, never an overwrite, so progress charts and audits always work.
- Plan and reality are separate: targets (what the coach prescribed) and logs (what the client did) live in different tables and are compared by queries.
- Templates become instances: exercise template, then program, then scheduled workout, then logged set.
- Derived numbers (BMI, TDEE, estimated 1RM) are calculated from stored inputs; when a number is saved, the formula name and version are saved with it.
- Every table carries `created_at`, `updated_at` and a soft-delete `deleted_at`, because gyms need history.

### The eight modules

1. Identity and access: users, gyms, memberships, roles.
2. Client profile and body data: personal details, health screening, measurements, photos.
3. Goals and training styles: strength, hypertrophy, cutting, endurance and their parameters.
4. Exercise library and workouts: exercises, programs, sessions, logged sets.
5. Nutrition: diet types, targets, meal plans, food log, supplements.
6. Progress and analytics: calculated metrics, trends, check-ins.
7. Rules and recommendations: configurable if-then rules that flag plateaus and suggest changes.
8. Compliance and audit: consents, access log, data export and deletion.

## Client profile and body data

A client record has four layers: a stable profile, a health screening, dated check-ins and progress photos. The first two change rarely; the last two grow with every visit.

### Fields to store

| Layer | Field | Type and unit | Example | Why it is needed |
| --- | --- | --- | --- | --- |
| Profile | date\_of\_birth | date | 1994-03-18 | Age for BMR and heart-rate formulas |
| Profile | sex\_for\_formulas | enum: male, female | male | BMR and body-fat formulas come in male and female versions; label it "sex used for calculations", separate from gender identity |
| Profile | height\_cm | numeric(4,1) | 178.0 | BMI, body fat, BMR |
| Profile | training\_experience | enum: beginner, intermediate, advanced | intermediate | Picks default volume and progression |
| Profile | days\_per\_week | smallint | 4 | Chooses the program split |
| Profile | equipment\_access | enum: full\_gym, home\_basic, bodyweight | full\_gym | Filters the exercise list |
| Profile | activity\_level | enum: sedentary, light, moderate, very\_active, extra\_active | moderate | Activity multiplier for daily calories |
| Screening | PAR-Q+ answers | jsonb plus signed\_at | all answered no | Flags who needs a doctor's clearance first |
| Screening | injuries | rows: body\_part, side, status, notes | left shoulder, recovering | Blocks exercises that load the injury |
| Screening | allergies and diet restrictions | rows: kind, label | peanut allergy, vegetarian | Filters foods and meal plans |
| Check-in | weight\_kg | numeric(5,2) | 84.70 | Trend, BMI, calorie targets |
| Check-in | body\_fat\_pct and body\_fat\_method | numeric(4,1) plus enum | 18.5, navy\_tape | Lean mass and cutting progress |
| Check-in | circumferences | one row per site, cm | waist 88.6 | Navy formula; shows change when scale weight stalls |
| Check-in | resting\_hr\_bpm, bp\_systolic, bp\_diastolic | smallint | 58, 118, 76 | Health flags |
| Check-in | skeletal\_muscle\_kg, visceral\_fat\_level | numeric, optional | 38.2, 7 | Only when the gym owns a body-composition scale |
| Photos | angle, storage\_key, visibility | enum: front, side, back | front-2026-09-28.jpg | Visual progress, private by default |

### Measurement rules

- Store raw measurements (waist, neck, hip, height), not conclusions. Body fat is computed from them, and any saved result keeps its method name and formula version.
- The Navy tape method [needs two circumference measures for men and three for women](https://med.libretexts.org/Courses/Irvine_Valley_College/Physiology_Labs_at_Home/03:_Anthropometrics/3.02:_Part_B-_Circumference_Measures/3.2.04:_Part_B4-_The_U.S._Navy_body_fat_estimation_formula): neck and waist, plus hip for women. Make hip required only when `sex_for_formulas` is female.
- Treat tape-based body fat as an estimate. A [2022 study](https://www.frontiersin.org/journals/physiology/articles/10.3389/fphys.2022.868627/full) checked military circumference equations against DXA scans with special attention to women and people over 30, so the method label matters.
- Always save `body_fat_method` (navy\_tape, caliper, smart\_scale, inbody, dexa). Progress charts should compare readings of the same method only.
- Screen with the [PAR-Q+](https://vancouver.ca/files/cov/parq-plus.pdf): seven general health questions, and a yes to any of them leads to follow-up questions. Store the answers and the signature date, never just a pass or fail.
- Suggested defaults, all configurable per gym: weigh-in weekly, tape measurements every four weeks, photos every four weeks.
- Soft validation, not hard blocks: warn when weight changes more than 3 kg between weekly check-ins, or body fat is under 5% or over 60%.

### Example: four weekly check-ins

Client is male, 178 cm. Body fat comes from the Navy formula; BMI is weight divided by height squared.

```csv
checkin_date,weight_kg,waist_cm,neck_cm,body_fat_pct,body_fat_method,bmi
2026-09-07,86.2,90.5,39.0,19.9,navy_tape,27.2
2026-09-14,85.6,89.8,39.0,19.4,navy_tape,27.0
2026-09-21,85.1,89.2,39.2,18.8,navy_tape,26.9
2026-09-28,84.7,88.6,39.0,18.5,navy_tape,26.7
```

Over three weeks the client lost 1.5 kg, about 0.6% of body weight per week, and the waist shrank 1.9 cm. The progress module reads exactly these rows.

## Goals and training styles

Keep two things apart: what the client wants (the goal) and how they lift (the training style). A goal fills in a default training style, nutrition phase and cardio target, and the coach can override each one.

### From goal to configuration

| Client goal | Training style | Nutrition phase | Cardio | Main progress metric |
| --- | --- | --- | --- | --- |
| Get stronger | strength | maintenance or small surplus | low | estimated 1RM on key lifts |
| Build muscle (bulk) | hypertrophy | surplus | low | lean mass, weekly weight gain, weekly hard sets |
| Get ripped (cut) | hypertrophy | deficit | moderate | body fat %, waist, weight lost per week |
| Get defined (recomposition) | hypertrophy | maintenance or small deficit | moderate | waist down, weight steady, lifts up |
| Endurance and conditioning | endurance | maintenance | high | reps at a fixed load, session time |
| Athletic power | power | maintenance | varies | jump height or bar speed, if measured |
| General health | mixed | maintenance | moderate | adherence and weight trend |

"Ripped" and "defined" are body-composition goals, not lifting styles. Lifting stays hypertrophy-style because [resistance training can limit muscle loss during contest preparation](https://ro.ecu.edu.au/ecuworkspost2013/1869), while a calorie deficit removes the fat. "Ripped" means a deeper deficit and a lower target body fat; "defined" means a smaller deficit at a steadier weight.

### Training style parameters

These are starting defaults, stored as editable data rather than code, so a gym can change them and the platform can update them as the research moves. ACSM has published [an updated resistance-training position stand](https://acsm.org/wp-content/uploads/2026/03/Pronouncement-ppt-deck_resistance-training-ps.pdf) that replaces its 2009 one, so recheck the defaults against it before launch.

| Style | Reps per set | Intensity (% of 1RM) | Rest between sets | Basis |
| --- | --- | --- | --- | --- |
| strength | 1 to 6 | about 80 to 95 | 2 to 5 min | Common coaching convention, not from one source |
| hypertrophy | mostly 6 to 12, up to 15 | 70 to 80 | 1 to 3 min | [Helms et al.](https://ro.ecu.edu.au/ecuworkspost2013/1869); [ACSM 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/) suggests 1 to 2 min |
| endurance | above 15 | 40 to 60 | under 90 s | [ACSM 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/) |
| power | low reps, moved fast | 0 to 60 lower body, 30 to 60 upper body (light-load method) | long enough to stay fast | [ACSM 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/) |

### Hypertrophy volume and frequency

- Weekly hard sets per muscle: default range 10 to 20. A [2022 meta-analysis](https://pubmed.ncbi.nlm.nih.gov/35291645/) grouped studies as low (under 12), moderate (12 to 20) and high (over 20) weekly sets and found no difference between moderate and high for quadriceps and biceps.
- An earlier [dose-response meta-regression](https://www.pubmed.gov/27433992/) found that more weekly sets produced greater muscle gain, so the platform should count sets per muscle per week and show it to the coach.
- Frequency: train each muscle at least twice a week. Contest-prep guidance also suggests roughly 40 to 70 reps per muscle group per session ([source](https://ro.ecu.edu.au/ecuworkspost2013/1869)).
- Effort: store `target_rir` (reps in reserve) and the client's `rpe` per set. On the [RIR-based RPE scale](https://core.ac.uk/download/85256189.pdf) each RPE value maps to a number of reps left in the tank: 10 means none, 9 means one, 8 means two.

### How it is stored

- `training_styles`: code, name, reps\_min, reps\_max, pct\_1rm\_min, pct\_1rm\_max, rest\_sec\_min, rest\_sec\_max, weekly\_sets\_min, weekly\_sets\_max, min\_sessions\_per\_muscle\_week, default\_target\_rir, and a nullable `gym_id` (null means platform default; gyms copy and edit).
- `goal_templates`: goal\_type, default\_training\_style\_id, default\_nutrition\_phase, cardio\_sessions\_per\_week, weekly\_weight\_change\_pct\_min and \_max.
- `client_goals`: the client's actual goal, targets, dates and chosen overrides, with a status (active, achieved, abandoned) so history stays.

### Example: a cut

```json
{
  "client_id": "c_0192",
  "goal_type": "cut",
  "start_date": "2026-12-14",
  "target_date": "2027-03-01",
  "start_weight_kg": 84.7,
  "start_body_fat_pct": 18.5,
  "target_body_fat_pct": 12.0,
  "training_style": "hypertrophy",
  "nutrition_phase": "deficit",
  "cardio_sessions_per_week": 2
}
```

Lean mass is 69.0 kg (84.7 kg at 18.5% fat). Reaching 12% at the same lean mass means about 78.4 kg, so 6.3 kg of fat to lose. Over 11 weeks that is 0.57 kg a week, or 0.67% of body weight, which sits inside the [0.5 to 1% weekly loss recommended for contest preparation](https://openrepository.aut.ac.nz/items/723f44d2-7c20-4214-ba62-987339099039). A target needing more than 1% a week should raise a warning on the goal screen.

## Exercise library and workout logging

Three layers stay separate: the exercise library is shared reference data, a program is the plan, and sessions with set logs record what actually happened. Comparing plan to reality is then a query, not a data-cleaning job.

### Exercise library

- Each exercise carries: name, category (strength, cardio, mobility, plyometric), movement\_pattern (squat, hinge, push, pull, carry, lunge, core), mechanics (compound or isolation), is\_unilateral, logging\_type (weight\_reps, reps\_only, time, distance\_time), instructions, video\_url and difficulty.
- Muscles sit in a link table with a role of primary or secondary, so a "chest" filter finds bench press (primary) and overhead press (secondary).
- Equipment sits in a link table, and a client's `equipment_access` filters the list.
- Contraindicated body parts (shoulder, lower back, knee) let a logged injury hide exercises automatically.
- Scope: platform exercises have a null `gym_id` and are read-only; a gym can add its own or clone a platform exercise and edit the copy.
- Prior art to seed from: the open-source [wger](https://raw.githubusercontent.com/wger-project/wger/master/README.md) app tracks workouts, weight and diet and doubles as a simple gym management tool, and the [exercemus dataset](https://github.com/exercemus/exercises) lists categories, equipment, muscles, a muscle-to-group map, and primary muscles and instructions per exercise. Check each licence before copying any data.

### Programs: the plan

- `programs`: name, goal\_type, training\_style\_id, length in weeks, is\_template, client\_id (null for templates), created\_by.
- `program_days`: week number, day number and a label such as "Push A".
- `program_day_exercises`: order, sets, rep\_min, rep\_max, target\_rir, rest\_sec, tempo, superset\_group, notes.
- Cloning a template to a client copies the rows; later edits to the copy never touch the template.
- Each exercise line can carry a progression rule, for example double progression: when every set reaches rep\_max at the target RIR, add 2.5 kg and drop back to rep\_min.

### Sessions and sets: what happened

- `workout_sessions`: client, program\_day\_id (null for an unplanned workout), started\_at, ended\_at, session\_rpe, notes.
- `set_logs`: session, exercise, set\_number, weight\_kg, reps, rpe, duration\_s, distance\_m, is\_warmup, notes.
- Warm-up sets are flagged and excluded from volume counts.
- Estimated 1RM is calculated from the set, never typed in (see the calculations section).
- Give every set a client-generated UUID so a phone logging offline on the gym floor can sync without creating duplicates.

### Example: Push A for hypertrophy

| Order | Exercise | Sets x reps | Target RIR | Rest |
| --- | --- | --- | --- | --- |
| 1 | Barbell bench press | 4 x 6 to 10 | 2 | 120 s |
| 2 | Incline dumbbell press | 3 x 8 to 12 | 2 | 90 s |
| 3 | Seated dumbbell shoulder press | 3 x 8 to 12 | 2 | 90 s |
| 4 | Cable lateral raise | 3 x 12 to 15 | 1 | 60 s |
| 5 | Triceps pushdown | 3 x 10 to 15 | 1 | 60 s |

The first two lines give 7 direct chest sets per session. Run Push A twice a week and chest gets 14 weekly sets, inside the default 10 to 20 range.

What the client logged on the bench press:

```csv
session_id,exercise,set_no,weight_kg,reps,rpe,is_warmup
s_0451,Barbell bench press,1,40,10,,true
s_0451,Barbell bench press,2,80,8,8,false
s_0451,Barbell bench press,3,80,8,8.5,false
s_0451,Barbell bench press,4,80,7,9,false
```

The three working sets total 23 reps at 80 kg, or 1,840 kg of volume load (weight x reps). The warm-up is not counted.

## Nutrition

Model nutrition as three separate choices: the phase (energy balance), the diet pattern (which foods) and the restrictions (allergies and exclusions). Mixing them in one field is what makes most diet apps rigid.

### Phases, patterns and restrictions

- Phase: cut, maintenance, lean\_bulk, recomp. It sets calories relative to maintenance.
- Diet pattern: balanced, high\_protein, vegetarian, vegan, low\_carb, keto, mediterranean, gluten\_free. It filters which foods and meal templates are offered.
- Restrictions: allergies and intolerances from the client's screening (peanut, lactose, shellfish). They are hard filters, never suggestions.
- Optional eating window (for example 12:00 to 20:00) for clients who fast intermittently.

### Target ranges by phase

All values are starting defaults the coach can override per client.

| Phase | Calories | Protein | Fat | Carbs | Weekly body-weight change |
| --- | --- | --- | --- | --- | --- |
| cut | Deficit sized to the weekly loss target | 2.3 to 3.1 g per kg of lean mass ([Helms et al.](https://openrepository.aut.ac.nz/items/723f44d2-7c20-4214-ba62-987339099039)) | 15 to 30% of calories (same source) | Remainder | Lose 0.5 to 1% |
| maintenance | Estimated daily need | 1.4 to 2.0 g per kg of body weight ([ISSN](https://pubmed.ncbi.nlm.nih.gov/28642676/)) | App default 25% of calories | Remainder | Hold within 0.5% |
| lean\_bulk | About 5% above maintenance | 1.4 to 2.0 g per kg of body weight (ISSN) | App default 25% of calories | Remainder | Gain slowly; adjust by trend |
| recomp | Maintenance to a small deficit (app default, up to 10%) | Upper end of 1.4 to 2.0 g per kg (ISSN) | App default 25% of calories | Remainder | Weight roughly steady, waist down |

Why a small bulk surplus: in an eight-week trial of trained lifters, [5% and 15% surpluses](https://pmc.ncbi.nlm.nih.gov/articles/PMC10620361/) were compared, and the faster weight gain mainly added fat rather than extra strength or muscle size.

Meal structure defaults: [ISSN](https://pubmed.ncbi.nlm.nih.gov/28642676/) suggests about 0.25 g of high-quality protein per kg of body weight per meal, or an absolute 20 to 40 g, and Helms et al. suggest three to six meals a day. Store `meals_per_day` and a per-meal protein target.

### How it is stored

- `nutrition_plans`: client, phase, diet\_pattern, kcal\_target, protein\_g, fat\_g, carb\_g, water\_ml, meals\_per\_day, bmr\_method, activity\_multiplier, start\_date, end\_date, created\_by. A new plan closes the old one, so every past target stays on record.
- `foods`: name, brand, source (usda\_fdc, custom, branded), source\_id, and kcal, protein, fat, carbs, fibre, sodium per 100 g, plus a nullable `gym_id` for gym-created foods.
- `food_servings`: food, label ("1 cup cooked"), grams.
- `meal_templates` and `meal_template_items`: reusable meals and their foods, tagged with the diet patterns they suit.
- `meal_plan_days`: a plan's training-day and rest-day layouts, each with meals and items.
- `food_log_entries`: client, logged\_at, meal\_type, food, quantity\_g, and a snapshot of kcal, protein, fat and carbs at logging time, so later edits to a food never rewrite history.
- `supplements` and `client_supplements`: catalogue plus dose, unit, timing and dates. Helms et al. found creatine monohydrate, caffeine and beta-alanine to be the supplements with beneficial effects for contest preparation, so seed those first and let the coach record dosing; the app should not generate dosing advice itself.
- Food data source: the USDA [FoodData Central API](https://fdc.nal.usda.gov/api-guide) offers REST access to its foods, and its [download page](https://fdc.nal.usda.gov/download-datasets) offers bulk files. Read its licensing section before importing.

### Example: targets and a log

Client: 84.7 kg, 69.0 kg lean mass, estimated daily need 2,797 kcal (Mifflin-St Jeor times a 1.55 activity multiplier). A 20% deficit gives 2,238 kcal a day.

| Target | Rule | Result |
| --- | --- | --- |
| Calories | 2,797 x 0.80 | 2,238 kcal |
| Protein | 2.3 g x 69.0 kg lean mass | 159 g (636 kcal) |
| Fat | 25% of 2,238 kcal, at 9 kcal per g | 62 g (560 kcal) |
| Carbs | Remaining 1,042 kcal, at 4 kcal per g | 261 g |

The 560 kcal daily deficit is roughly 0.5 kg of fat a week by the common 7,700 kcal-per-kg rule of thumb, inside the 0.5 to 1% target. Real response varies, so the weekly weight trend decides the next adjustment.

Two food log entries, with rounded illustrative nutrient values:

```csv
logged_at,meal_type,food,quantity_g,kcal,protein_g,fat_g,carb_g
2026-12-14 12:40,lunch,Chicken breast cooked,150,248,46.5,5.4,0.0
2026-12-14 12:40,lunch,White rice cooked,200,260,5.4,0.6,56.0
```

An "on-target day" for adherence can be defined as calories within 10% of target and protein at 90% or more of target; both thresholds are gym settings.

## Progress tracking and calculations

The app stores raw inputs and computes everything else with named, versioned formulas. Each saved result keeps its formula code and version, so an improved formula never silently rewrites a client's history.

### Body composition

BMI, with weight in kg and height in metres:

```latex
BMI = \frac{W}{H^{2}}
```

U.S. Navy body fat, men. The published formulas work in inches, so convert centimetres first (divide by 2.54). See the [formula summary](https://www.inchcalculator.com/navy-body-fat-calculator/) and the [original Navy study for men](https://apps.dtic.mil/sti/pdfs/ADA143890.pdf):

```latex
\%BF = 86.010\,\log_{10}(\text{waist} - \text{neck}) - 70.041\,\log_{10}(\text{height}) + 36.76
```

U.S. Navy body fat, women (adds hip; [original study](https://apps.dtic.mil/sti/pdfs/ADA146456.pdf)):

```latex
\%BF = 163.205\,\log_{10}(\text{waist} + \text{hip} - \text{neck}) - 97.684\,\log_{10}(\text{height}) - 78.387
```

Lean body mass and fat mass:

```latex
LBM = W \times \left(1 - \frac{\%BF}{100}\right), \qquad FM = W - LBM
```

BMI cannot tell muscle from fat, so a muscular client can read as overweight. The example client below has a BMI of 26.7 and 18.5% body fat. Show BMI as a screening number and put body fat and waist first on the coach's screen.

### Energy needs

Mifflin-St Jeor resting energy, with age A in years ([equation](https://www.wikipedia.com/wiki/Harris-Benedict_equation)):

```latex
BMR_{men} = 10W + 6.25H - 5A + 5, \qquad BMR_{women} = 10W + 6.25H - 5A - 161
```

Katch-McArdle uses lean mass, so it needs a trustworthy body-fat reading ([equation](https://www.omnicalculator.com/fitness/bmr-katch-mcardle)):

```latex
BMR = 370 + 21.6 \times LBM
```

Which to use: one comparison of the equations says Mifflin-St Jeor is [the best-tested choice when body fat is unknown](https://fitnessvolt.com/tdee-calculator/formulas/), and Katch-McArdle is better when lean mass is measured well. Default to Katch-McArdle when the latest body-fat reading is from a caliper, scanner or tape taken within 30 days, and to Mifflin-St Jeor otherwise.

Daily energy need uses an activity factor AF. The usual convention is 1.2 (sedentary), 1.375 (light), 1.55 (moderate), 1.725 (very active) and 1.9 (extra active). Keep these in an `activity_levels` table so a gym can change them.

```latex
TDEE = BMR \times AF
```

Estimates are a starting point. After two to four weeks, back-calculate the real figure from logged intake and the weight trend, where the average daily intake is I, the weight change in kg is dW over d days, and 7,700 kcal per kg of body weight is a rough rule of thumb:

```latex
TDEE_{observed} = I - \frac{dW \times 7700}{d}
```

### Strength and training load

Estimated one-rep max from a set of weight w and r reps. [Epley and Brzycki](https://fitnessvolt.com/rpe-training/compare/e1rm-formulas/) are the two most common, and they give the same answer at 10 reps:

```latex
1RM_{Epley} = w\left(1 + \frac{r}{30}\right), \qquad 1RM_{Brzycki} = \frac{36\,w}{37 - r}
```

Both are best for sets of about 10 reps or fewer ([comparison](https://www.topendsports.com/testing/calculators/1repmax.htm)). Flag any estimate from a set above 10 reps as low confidence, and store which formula produced it.

Volume load for a session, and weekly hard sets for a muscle m, where each working set counts c = 1 if m is a primary muscle of the exercise and c = 0.5 if secondary (an app default, editable):

```latex
VL = \sum w_i \, r_i, \qquad S_m = \sum_{sets} c
```

### Trend and adherence

Scale weight jumps with water and meals, so judge progress on weekly averages, not single weigh-ins:

```latex
\Delta\% = \frac{\bar{W}_{this\ week} - \bar{W}_{last\ week}}{\bar{W}_{last\ week}} \times 100
```

- Workout adherence: sessions completed divided by sessions planned over the last 4 weeks.
- Nutrition adherence: on-target days divided by days with any food logged.
- Check-in adherence: check-ins done divided by check-ins scheduled.
- Composition change between two check-ins: report change in fat mass and lean mass, and the share of the weight change that was fat.

### Worked example

Male client, 32, 178 cm, 84.7 kg, waist 88.6 cm, neck 39.0 cm, moderate activity (AF 1.55).

| Metric | Result |
| --- | --- |
| BMI | 26.7 |
| Navy body fat | 18.5% |
| Lean body mass | 69.0 kg |
| Mifflin-St Jeor BMR | 1,804 kcal |
| Katch-McArdle BMR | 1,861 kcal |
| TDEE from Mifflin-St Jeor | 2,797 kcal |
| Bench press 80 kg x 8: Epley, Brzycki | 101.3 kg, 99.3 kg |

The two BMR figures differ by 57 kcal. That is normal: standard equations can [underestimate the needs of athletes](https://www.topendsports.com/health/tests/bmr.htm), which is another reason to correct the estimate from observed data.

### Saving results

`calculated_metrics`: client\_id, checkin\_id (nullable), metric\_code, value, unit, formula\_code, formula\_version, inputs (jsonb snapshot), computed\_at. Example row: metric\_code `body_fat_pct`, value 18.5, formula\_code `navy_male`, formula\_version 1, inputs `{"height_cm":178,"waist_cm":88.6,"neck_cm":39.0}`.

## Rules and recommendations

The engine watches each client's data and turns patterns into pending recommendations for the coach. It suggests; a coach approves. The only exceptions are safety rules, which block an action until someone clears them.

### Principles

- Parameterised rule templates first: a fixed set of rule types whose thresholds a gym can edit. Free-form scripting is a later step, if ever.
- Every recommendation stores the inputs that triggered it, so the coach and the client can see why it appeared.
- A cooldown per rule (default 14 days) stops the same nudge repeating.
- A calorie floor protects clients: a suggestion never sets calories below the client's BMR. Sports-nutrition guidance on [athletes and BMR](https://www.topendsports.com/health/tests/bmr.htm) warns against eating below it.
- Evaluate after every check-in and workout, plus a nightly job for "nothing happened" rules such as missed check-ins.

### Starter rules

Thresholds are app defaults, editable per gym.

| Rule | Trigger | Suggested action |
| --- | --- | --- |
| Cut stalled | Goal is cut; the last two weekly weight changes are both slower than -0.3%; nutrition adherence is 80% or more | Lower calories by 150 kcal, or add one cardio session |
| Cut too fast | Weekly loss above 1% for two weeks (the [0.5 to 1% guidance](https://openrepository.aut.ac.nz/items/723f44d2-7c20-4214-ba62-987339099039) is the ceiling) | Raise calories by 150 kcal and check strength trend |
| Bulk too fast | Weekly gain above 0.5% for three weeks | Lower the surplus; larger surpluses [mainly added fat in one trial](https://pmc.ncbi.nlm.nih.gov/articles/PMC10620361/) |
| Lift plateau | Estimated 1RM on a main lift has not risen in 3 weeks and workout adherence is 90% or more | Review sleep and food, add a set, or schedule a deload |
| Deload due | 6 consecutive training weeks, or session RPE rising while reps fall | Schedule a lighter week at about half the usual sets |
| Low protein | Protein under 90% of target on 4 of the last 7 logged days | Message the client with food suggestions |
| Missed check-in | No weigh-in for 14 days | Reminder to client, flag to coach |
| Low attendance | Under 60% of planned workouts in 4 weeks | Coach outreach task |
| Muscle loss risk | On a cut, fat mass fell by less than half of the weight lost | Ease the deficit and review protein and training volume |
| Aggressive goal | A new goal needs more than 1% weekly change | Warn the coach before the goal is saved |
| New injury | Injury logged | Hide exercises that load that body part and notify the coach |
| Safety flag | A PAR-Q+ yes answer without clearance, or resting heart rate or blood pressure outside gym limits | Block the program start until a coach records medical clearance |

### Example rule: cut stalled

```json
{
  "code": "cut_stalled",
  "applies_to": { "goal_type": "cut" },
  "condition": {
    "all": [
      { "metric": "weekly_weight_change_pct", "weeks": 2, "op": ">", "value": -0.3 },
      { "metric": "nutrition_on_target_ratio", "window_days": 14, "op": ">=", "value": 0.8 }
    ]
  },
  "action": { "type": "adjust_calories", "kcal_delta": -150, "needs_approval": true },
  "cooldown_days": 14
}
```

The client's weekly average weights are 84.70, 84.63 and 84.56 kg, so both weekly changes are -0.08%. They hit the calorie target on 12 of 14 days (0.86). Both conditions pass, so the engine creates a pending recommendation:

- Message: "Weight has been flat for two weeks while you followed the plan."
- Suggested change: 2,238 to 2,088 kcal, taking about 38 g from carbs (261 g to 223 g). That stays above the client's 1,804 kcal BMR.
- Alternative: add one 30-minute cardio session instead.
- Status: pending until the coach approves, edits or dismisses it.

### How it is stored

- `rules`: code, name, nullable `gym_id` (null for platform rules), applies\_to (jsonb), condition (jsonb), action (jsonb), severity (info, suggestion, safety), cooldown\_days, enabled.
- `rule_evaluations`: rule, client, evaluated\_at, matched, inputs (jsonb). Keep for 90 days, then thin out.
- `recommendations`: client, rule, message, suggested\_change (jsonb), status (pending, approved, edited, dismissed, applied, expired), reviewed\_by, reviewed\_at, applied\_at.
- Approving a nutrition recommendation creates a new `nutrition_plans` row; approving a training one creates a new program version. The recommendation row links to what it produced.

## Database schema

The schema has 47 tables in eight modules plus four views, written for PostgreSQL 16. It was loaded into a real PostgreSQL 16 server, and the worked examples in this doc were reproduced from it. The files `schema.sql` (tables, views, starter data, security) and `sample_data.sql` (the example client) come with this doc.

&#91;embedded content: module map · 8 modules around client\_profiles\]

Every client-owned table points back to one client\_profiles row, so a client's whole history can be read, exported or erased from that one key.

### Tables by module

| Module | Tables | Count |
| --- | --- | --- |
| 1. Identity and access | gyms, users, platform\_admins, gym\_memberships, client\_profiles, client\_staff\_assignments | 6 |
| 2. Health and body data | health\_screenings, client\_injuries, client\_restrictions, body\_checkins, circumference\_readings, skinfold\_readings, progress\_photos | 7 |
| 3. Goals and styles | training\_styles, goal\_templates, client\_goals | 3 |
| 4. Exercises and workouts | muscles, equipment, exercises, exercise\_muscles, exercise\_equipment, exercise\_contraindications, programs, program\_days, program\_day\_exercises, workout\_sessions, set\_logs | 11 |
| 5. Nutrition | activity\_levels, nutrition\_plans, foods, food\_servings, meal\_templates, meal\_template\_items, meal\_plan\_days, meal\_plan\_meals, meal\_plan\_items, food\_log\_entries, supplements, client\_supplements | 12 |
| 6. Progress | calculated\_metrics, weekly\_client\_summaries | 2 |
| 7. Rules and recommendations | rules, rule\_evaluations, recommendations | 3 |
| 8. Compliance and audit | consents, audit\_log, data\_requests | 3 |

Views: `v_set_e1rm` (estimated 1RM per working set), `v_weekly_muscle_sets` (weekly hard sets per muscle), `v_weight_trend` (weekly average weight and change) and `v_nutrition_days` (daily food totals against the open plan).

### What the database enforces

Each rule below was tested against the loaded schema.

- **Tenant isolation.** Row-level security filters every gym-owned table by `app.current_gym_id`. A session set to gym 2 saw 0 clients and 0 check-ins from gym 1, and a session with no gym set saw nothing. The app must connect as a non-owner role.
- **No cross-gym rows.** Client-owned tables use a composite foreign key (gym\_id, client\_id), so a row tagged gym 2 cannot point at a gym 1 client.
- **Shared reference data is read-only for gyms.** Platform exercises, foods and rules have a null `gym_id`; a gym can read them but an update is refused.
- **Client profiles need a client membership.** A trigger rejects a profile attached to a trainer or admin membership.
- **One open nutrition plan and one active goal per client.** Creating a new plan means closing the old one first.
- **Body fat needs a method.** A check-in with `body_fat_pct` but no `body_fat_method` is rejected. Hard sanity limits also apply: weight 20 to 400 kg, body fat 2 to 70%, height 100 to 250 cm.
- **Append-only audit log.** Updates and deletes on `audit_log` raise an error.
- **Housekeeping.** `updated_at` is maintained by a trigger, and soft delete (`deleted_at`) exists on users, gyms, clients, check-ins and photos.

### Design choices to confirm

- Types such as goal\_type and body fat method are PostgreSQL enums. Adding a value later is `ALTER TYPE ... ADD VALUE`; if gyms need their own custom values, switch that column to a lookup table.
- Primary keys are UUIDs so phones can create rows offline; the cost is larger indexes than integer keys.
- Everything is stored metric. Display units come from the user's `display_units` or the gym's `default_units`.

### Example queries

Weekly average weight and change, from the four check-ins in the sample data:

```sql
SELECT week_start, avg_weight_kg, weekly_change_pct
FROM v_weight_trend
ORDER BY week_start;
```

| week\_start | avg\_weight\_kg | weekly\_change\_pct |
| --- | --- | --- |
| 2026-09-07 | 86.20 | (none) |
| 2026-09-14 | 85.60 | -0.70 |
| 2026-09-21 | 85.10 | -0.58 |
| 2026-09-28 | 84.70 | -0.47 |

Weekly hard sets per muscle after the one logged bench-press session (3 working sets; the warm-up is excluded; secondary muscles count half):

```sql
SELECT muscle, weekly_sets
FROM v_weekly_muscle_sets
ORDER BY weekly_sets DESC, muscle;
```

The result is chest 3.0, front\_delts 1.5 and triceps 1.5. The same session's best set (80 kg x 8) returns an estimated 1RM of 101.3 kg with Epley and 99.3 kg with Brzycki from `v_set_e1rm`.

## Privacy, security and build roadmap

Weight, body fat, injuries, screening answers and photos are health data, so privacy design belongs in the first release, not the last. This is a summary of what practitioners and companies publish, not legal advice; have a lawyer review it for each country and state you sell in.

### Privacy and compliance

- **EU and UK.** Under GDPR Article 9, health data is special category data and needs an explicit legal basis. A [practitioner guide for gyms](https://dev.to/custodiaadmin/gdpr-for-gyms-and-fitness-businesses-member-data-health-information-and-biometrics-1d0e) names PAR-Q forms as special category data, and a [guide for trainers](https://dev.to/custodiaadmin/gdpr-for-personal-trainers-how-to-handle-client-health-data-compliantly-3d71) says height, weight and body fat are generally treated as health data when used to assess physical condition.
- **US.** HIPAA covers [data held by covered entities and their business associates](https://iapp.org/news/a/precision-nutrition-and-biometric-privacy-in-health-tech), which a gym usually is not. State consumer-health-data laws can still apply: MyFitnessPal's [Washington notice](https://www.myfitnesspal.com/washington-health-data-privacy-policy) lists body measurements, BMI, calorie counts, dietary habits and fitness goals as consumer health data, and another app's [notice](https://betterme.world/de/consumer-health-data-privacy-policy) cites both Washington's My Health My Data Act and Nevada's SB 370.
- **What the schema already supports.** `consents` records who agreed to what and under which policy version; `data_requests` tracks export and erasure; `ON DELETE CASCADE` on client-owned tables makes erasure a single delete; `audit_log` records staff access.
- **Still to build.** A retention setting per gym (for example, delete data a set number of months after a membership ends), guardian consent for clients under 18, and a process for erasure requests that reach backups.

### Security checklist

- Sign-in through an identity provider (`users.auth_subject`), with multi-factor sign-in required for staff.
- Defence in depth: role checks in the app plus row-level security in the database.
- Progress photos in a private bucket, served through short-lived signed URLs; `visibility` defaults to private.
- Staff see only assigned clients unless a gym admin grants wider access; every staff read of a client record writes an `audit_log` row.
- Platform support access needs a written reason stored in `audit_log.reason`.
- Encrypt data in transit and at rest, encrypt backups, and test a restore before launch.
- Run an OWASP Top 10 review before the first gym goes live.
- Safety floors in the product: calorie suggestions never go below the client's BMR, aggressive goals need coach sign-off, and the app never diagnoses.

### Build roadmap

| Phase | Tables | What a gym can do afterwards |
| --- | --- | --- |
| 1. Core (26 tables) | gyms, users, platform\_admins, gym\_memberships, client\_profiles, client\_staff\_assignments, health\_screenings, client\_injuries, body\_checkins, circumference\_readings, training\_styles, goal\_templates, client\_goals, muscles, equipment, exercises, exercise\_muscles, exercise\_equipment, exercise\_contraindications, programs, program\_days, program\_day\_exercises, workout\_sessions, set\_logs, consents, audit\_log | Onboard clients, screen them, record check-ins, set goals, build programs and log workouts |
| 2. Nutrition and progress (17 tables) | activity\_levels, nutrition\_plans, foods, food\_servings, meal\_templates, meal\_template\_items, meal\_plan\_days, meal\_plan\_meals, meal\_plan\_items, food\_log\_entries, client\_restrictions, supplements, client\_supplements, skinfold\_readings, progress\_photos, calculated\_metrics, weekly\_client\_summaries | Set calorie and macro targets, log food, track photos, see progress dashboards |
| 3. Rules and compliance tools (4 tables) | rules, rule\_evaluations, recommendations, data\_requests | Get coach recommendations, approve changes, handle export and erasure requests |

Build order inside each phase: tables, then the calculation library with tests against the worked examples in this doc, then screens.

### Open questions

- Which countries and US states will the first gyms be in? That decides consent wording and retention.
- Will clients log their own food, or will coaches only assign plans? This sets how much of phase 2 is needed first.
- Do you also need billing, class booking or door-access attendance? None of those are in this schema.
- Should the app import data from smart scales or wearables? The `source` column on check-ins is ready for it.

### Sources

- Body composition and energy: [Navy formula summary](https://www.inchcalculator.com/navy-body-fat-calculator/), [Navy study, men](https://apps.dtic.mil/sti/pdfs/ADA143890.pdf), [Navy study, women](https://apps.dtic.mil/sti/pdfs/ADA146456.pdf), [Navy tape sites](https://med.libretexts.org/Courses/Irvine_Valley_College/Physiology_Labs_at_Home/03:_Anthropometrics/3.02:_Part_B-_Circumference_Measures/3.2.04:_Part_B4-_The_U.S._Navy_body_fat_estimation_formula), [circumference equations vs DXA](https://www.frontiersin.org/journals/physiology/articles/10.3389/fphys.2022.868627/full), [Mifflin-St Jeor](https://www.wikipedia.com/wiki/Harris-Benedict_equation), [Katch-McArdle](https://www.omnicalculator.com/fitness/bmr-katch-mcardle), [BMR equation comparison](https://fitnessvolt.com/tdee-calculator/formulas/), [BMR for athletes](https://www.topendsports.com/health/tests/bmr.htm).
- Training: [ACSM 2009 position stand](https://pubmed.ncbi.nlm.nih.gov/19204579/), [ACSM updated position stand](https://acsm.org/wp-content/uploads/2026/03/Pronouncement-ppt-deck_resistance-training-ps.pdf), [contest-prep resistance training](https://ro.ecu.edu.au/ecuworkspost2013/1869), [volume systematic review, 2022](https://pubmed.ncbi.nlm.nih.gov/35291645/), [volume dose-response](https://www.pubmed.gov/27433992/), [RIR-based RPE](https://core.ac.uk/download/85256189.pdf), [1RM formulas](https://fitnessvolt.com/rpe-training/compare/e1rm-formulas/), [1RM accuracy by rep range](https://www.topendsports.com/testing/calculators/1repmax.htm).
- Nutrition: [Helms et al., contest-prep nutrition](https://openrepository.aut.ac.nz/items/723f44d2-7c20-4214-ba62-987339099039), [ISSN protein position stand](https://pubmed.ncbi.nlm.nih.gov/28642676/), [energy surplus trial](https://pmc.ncbi.nlm.nih.gov/articles/PMC10620361/), [USDA FoodData Central API](https://fdc.nal.usda.gov/api-guide).
- Screening and prior art: [PAR-Q+ form](https://vancouver.ca/files/cov/parq-plus.pdf), [wger](https://raw.githubusercontent.com/wger-project/wger/master/README.md), [exercemus exercise dataset](https://github.com/exercemus/exercises).
- Privacy: [IAPP on health data laws](https://iapp.org/news/a/precision-nutrition-and-biometric-privacy-in-health-tech), [GDPR for gyms](https://dev.to/custodiaadmin/gdpr-for-gyms-and-fitness-businesses-member-data-health-information-and-biometrics-1d0e), [GDPR for trainers](https://dev.to/custodiaadmin/gdpr-for-personal-trainers-how-to-handle-client-health-data-compliantly-3d71), [Washington consumer health data notice](https://www.myfitnesspal.com/washington-health-data-privacy-policy).
