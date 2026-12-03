package net.talaatharb.gameengine.sandbox;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.scene.Behaviour;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;
import net.talaatharb.gameengine.scene.components.BoxCollider;
import net.talaatharb.gameengine.scene.components.SpriteAnimator;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;

/**
 * A space shooter built from prefabs. The ship, bullets, enemies, enemy
 * bullets and explosions are template entities (sprite, animation and trigger
 * collider components) created with {@link Scene#instantiate}; a spawn listener
 * gives every instance the Java behaviour for its tag, the way the editor's
 * player attaches Groovy scripts to prefab instances.
 */
public class SpaceShooter extends SwingGame {
	static final String SHEET = "sprites/shooter.png";
	static final int WIDTH = 192;
	static final int HEIGHT = 240;
	static final int SIZE = 16;
	private static final double SECOND = 1_000_000_000.0;

	static final String SHIP = "ship";
	static final String BULLET = "bullet";
	static final String ENEMY = "enemy";
	static final String ENEMY_BULLET = "enemyBullet";
	static final String EXPLOSION = "explosion";

	/** Prefab templates by name; their tags select the behaviour attached on spawn. */
	private static final Map<String, Entity> PREFABS = Map.of(
			SHIP, prefab("Ship", "player", 0, "fly: 0-1 @12", 3, 2, 10, 11),
			BULLET, prefab("Bullet", BULLET, 4, null, 7, 4, 2, 7),
			ENEMY, prefab("Enemy", ENEMY, 2, "fly: 2-3 @4", 1, 2, 14, 9),
			ENEMY_BULLET, prefab("Enemy Bullet", ENEMY_BULLET, 5, null, 6, 6, 4, 4),
			EXPLOSION, prefab("Explosion", "effect", 6, "boom: 6-8 @10 once", 0, 0, 0, 0));

	private final Random random;
	private final Map<String, Function<Entity, Behaviour>> behaviours = new HashMap<>();
	private final double[][] stars = new double[40][3];
	private Scene scene;
	private Entity ship;
	private int score;
	private int lives;
	private int shotsFired;
	private double spawnTimer;
	private double elapsed;

	public SpaceShooter() {
		this(new Random());
	}

	SpaceShooter(Random random) {
		super(HEIGHT, WIDTH, 3, "Space Shooter");
		this.random = random;
		behaviours.put("player", Ship::new);
		behaviours.put(BULLET, Bullet::new);
		behaviours.put(ENEMY, Enemy::new);
		behaviours.put(ENEMY_BULLET, EnemyBullet::new);
		behaviours.put("effect", Explosion::new);
	}

	private static Entity prefab(String name, String tag, int frame, String clips,
			int colliderX, int colliderY, int colliderW, int colliderH) {
		Entity entity = new Entity(name, Shape.NONE);
		entity.setTag(tag);
		entity.setWidth(SIZE);
		entity.setHeight(SIZE);
		SpriteRenderer sprite = entity.addComponent(new SpriteRenderer());
		sprite.setImage(SHEET);
		sprite.setFrame(frame);
		if (clips != null) {
			SpriteAnimator animator = entity.addComponent(new SpriteAnimator());
			animator.setClips(clips);
			animator.setInitial(clips.substring(0, clips.indexOf(':')));
		}
		if (colliderW > 0) {
			BoxCollider collider = entity.addComponent(new BoxCollider());
			collider.setOffsetX(colliderX);
			collider.setOffsetY(colliderY);
			collider.setWidth(colliderW);
			collider.setHeight(colliderH);
			collider.setTrigger(true);
		}
		return entity;
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		scene = new Scene();
		scene.setName("Space Shooter");
		scene.setWidth(WIDTH);
		scene.setHeight(HEIGHT);
		scene.setBackground(0x0b0e1a);
		scene.setAssets(AssetManager.resources(spriteSheetLoader));
		scene.setPrefabs(PREFABS::get);
		scene.addSpawnListener(entity -> {
			Function<Entity, Behaviour> behaviour = behaviours.get(entity.getTag());
			if (behaviour != null) {
				entity.addBehaviour(behaviour.apply(entity));
			}
		});
		scene.start();
		for (double[] star : stars) {
			star[0] = random.nextDouble() * WIDTH;
			star[1] = random.nextDouble() * HEIGHT;
			star[2] = 10 + random.nextDouble() * 40;
		}
		score = 0;
		lives = 3;
		shotsFired = 0;
		spawnTimer = 1;
		elapsed = 0;
		ship = scene.instantiate(SHIP, (WIDTH - SIZE) / 2.0, HEIGHT - 32);
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (isGameOver() && (keyboard.consumeKeyPress(Keyboard.VK_ENTER)
				|| keyboard.consumeKeyPress(Keyboard.VK_R))) {
			reset();
			return;
		}
		double dt = delta / SECOND;
		elapsed += dt;
		for (double[] star : stars) {
			star[1] += star[2] * dt;
			if (star[1] >= HEIGHT) {
				star[1] -= HEIGHT;
				star[0] = random.nextDouble() * WIDTH;
			}
		}
		if (!isGameOver()) {
			spawnTimer -= dt;
			if (spawnTimer <= 0) {
				spawnTimer = Math.max(0.45, 1.4 - score * 0.004);
				scene.instantiate(ENEMY, random.nextDouble() * (WIDTH - SIZE), -SIZE);
			}
		}
		scene.update(delta);
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, WIDTH, HEIGHT, scene.getBackground());
		for (double[] star : stars) {
			int color = star[2] > 35 ? 0xc8d3f5 : 0x4a5578;
			renderer.fillRec((int) star[0], (int) star[1], 1, 1, color);
		}
		for (Entity entity : scene.getEntities()) {
			entity.render(renderer);
		}
		renderer.text("SCORE " + score, 4, 4, 0xf6e9bd);
		String hearts = "LIVES " + lives;
		renderer.text(hearts, WIDTH - 4 - Renderer.textWidth(hearts, 1), 4, 0xe94c4c);
		if (isGameOver()) {
			renderer.textCentered("GAME OVER", WIDTH / 2, 96, 0xe94c4c, 2);
			renderer.textCentered("ENTER RESTARTS", WIDTH / 2, 124, 0xf6e9bd, 1);
		} else if (elapsed < 4) {
			renderer.textCentered("ARROWS MOVE  SPACE FIRES", WIDTH / 2, 120, 0x91a9bf, 1);
		}
	}

	boolean isGameOver() {
		return lives <= 0;
	}

	Scene scene() {
		return scene;
	}

	Entity ship() {
		return ship;
	}

	int score() {
		return score;
	}

	int lives() {
		return lives;
	}

	int shotsFired() {
		return shotsFired;
	}

	private void explode(Entity at) {
		scene.instantiate(EXPLOSION, at.getX(), at.getY());
	}

	/** Moves with the arrow keys, fires bullet prefabs and loses lives on contact. */
	private final class Ship implements Behaviour {
		private final Entity entity;
		private double cooldown;
		private double invulnerable;

		Ship(Entity entity) {
			this.entity = entity;
		}

		@Override
		public void update(long delta) {
			double dt = delta / SECOND;
			Keyboard keyboard = input.getKeyboard();
			int dx = (keyboard.isKeyPressed(Keyboard.VK_RIGHT) ? 1 : 0) - (keyboard.isKeyPressed(Keyboard.VK_LEFT) ? 1 : 0);
			int dy = (keyboard.isKeyPressed(Keyboard.VK_DOWN) ? 1 : 0) - (keyboard.isKeyPressed(Keyboard.VK_UP) ? 1 : 0);
			entity.setX(clamp(entity.getX() + dx * 110 * dt, 0, WIDTH - SIZE));
			entity.setY(clamp(entity.getY() + dy * 110 * dt, HEIGHT / 2.0, HEIGHT - SIZE));
			cooldown -= dt;
			if (cooldown <= 0 && (keyboard.isKeyPressed(Keyboard.VK_SPACE) || keyboard.isKeyPressed(Keyboard.VK_Z))) {
				cooldown = 0.16;
				shotsFired++;
				scene.instantiate(BULLET, entity.getX(), entity.getY() - 8);
			}
			if (invulnerable > 0) {
				invulnerable -= dt;
				entity.getComponent(SpriteRenderer.class).setEnabled(invulnerable <= 0 || (int) (invulnerable * 10) % 2 == 0);
			}
		}

		@Override
		public void onTriggerEnter(Entity other) {
			if (invulnerable > 0 || !(other.hasTag(ENEMY) || other.hasTag(ENEMY_BULLET))) {
				return;
			}
			lives--;
			invulnerable = 2;
			if (lives <= 0) {
				explode(entity);
				entity.destroy();
			}
		}
	}

	/** Flies up until it leaves the screen or hits an enemy. */
	private final class Bullet implements Behaviour {
		private final Entity entity;

		Bullet(Entity entity) {
			this.entity = entity;
		}

		@Override
		public void update(long delta) {
			entity.setY(entity.getY() - 220 * delta / SECOND);
			if (entity.getY() < -SIZE) {
				entity.destroy();
			}
		}

		@Override
		public void onTriggerEnter(Entity other) {
			if (other.hasTag(ENEMY)) {
				entity.destroy();
			}
		}
	}

	/** Sways down the screen firing at the ship; two hits destroy it. */
	private final class Enemy implements Behaviour {
		private final Entity entity;
		private double baseX;
		private double time;
		private double fireTimer;
		private int health = 2;

		Enemy(Entity entity) {
			this.entity = entity;
		}

		@Override
		public void start() {
			baseX = entity.getX();
			time = random.nextDouble() * Math.PI * 2;
			fireTimer = 1.2 + random.nextDouble() * 1.4;
		}

		@Override
		public void update(long delta) {
			double dt = delta / SECOND;
			time += dt;
			entity.setX(clamp(baseX + Math.sin(time * 2) * 20, 0, WIDTH - SIZE));
			entity.setY(entity.getY() + 18 * dt);
			fireTimer -= dt;
			if (fireTimer <= 0 && !isGameOver()) {
				fireTimer = 1.6 + random.nextDouble() * 1.4;
				scene.instantiate(ENEMY_BULLET, entity.getX(), entity.getY() + 8);
			}
			if (entity.getY() > HEIGHT) {
				entity.destroy();
			}
		}

		@Override
		public void onTriggerEnter(Entity other) {
			if (other.hasTag(BULLET) && --health <= 0) {
				score += 10;
				explode(entity);
				entity.destroy();
			} else if (other.hasTag("player")) {
				explode(entity);
				entity.destroy();
			}
		}
	}

	/** Flies towards where the ship was when it was fired. */
	private final class EnemyBullet implements Behaviour {
		private final Entity entity;
		private double vx;
		private double vy = 1;

		EnemyBullet(Entity entity) {
			this.entity = entity;
		}

		@Override
		public void start() {
			Entity target = scene.findTagged("player");
			if (target != null) {
				vx = target.getX() - entity.getX();
				vy = Math.max(20, target.getY() - entity.getY());
			}
			double length = Math.hypot(vx, vy);
			vx = vx / length * 90;
			vy = vy / length * 90;
		}

		@Override
		public void update(long delta) {
			double dt = delta / SECOND;
			entity.setX(entity.getX() + vx * dt);
			entity.setY(entity.getY() + vy * dt);
			if (entity.getY() > HEIGHT || entity.getX() < -SIZE || entity.getX() > WIDTH) {
				entity.destroy();
			}
		}

		@Override
		public void onTriggerEnter(Entity other) {
			if (other.hasTag("player")) {
				entity.destroy();
			}
		}
	}

	/** Plays its one-shot animation and removes itself. */
	private static final class Explosion implements Behaviour {
		private final Entity entity;
		private double life = 0.3;

		Explosion(Entity entity) {
			this.entity = entity;
		}

		@Override
		public void update(long delta) {
			life -= delta / SECOND;
			if (life <= 0) {
				entity.destroy();
			}
		}
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
