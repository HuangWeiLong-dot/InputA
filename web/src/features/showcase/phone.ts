import * as T from 'three'
import mark from './mark.svg?raw'

export function context(w: number, h: number) {
  const c = document.createElement('canvas')
  c.width = w
  c.height = h
  return c.getContext('2d')!
}
export function texture(g: CanvasRenderingContext2D) {
  const t = new T.CanvasTexture(g.canvas)
  t.anisotropy = 4
  t.colorSpace = T.SRGBColorSpace
  return t
}
export function buildPhone(world: T.Scene) {
  const { sin, PI: pi } = Math
  let seed = 1789
  const rand = () => (seed = (seed * 16807) % 2147483647) / 2147483647
  function mesh<M extends T.Material>(
    parent: T.Object3D,
    geo: T.BufferGeometry,
    mat: M,
    x = 0,
    y = 0,
    z = 0,
  ) {
    const m = new T.Mesh(geo, mat)
    m.position.set(x, y, z)
    parent.add(m)
    return m
  }
  const basic = (color: number) => new T.MeshBasicMaterial({ color })
  let g = context(900, 1900)
  function ink(v: number) {
    v = Math.min(255, Math.max(0, Math.round(v)))
    return 'rgb(' + v + ',' + v + ',' + v + ')'
  }
  function label(s: string, x: number, y: number, f: string, c = 255) {
    g.fillStyle = ink(c)
    g.font = f
    g.fillText(s, x, y)
  }
  function disk(x: number, y: number, r: number, c: number) {
    g.fillStyle = ink(c)
    g.beginPath()
    g.arc(x, y, r, 0, 7)
    g.fill()
  }
  function icon(x: number, y: number, k = 1, c = 255) {
    g.save()
    g.translate(x, y)
    g.scale(k, k)
    g.translate(-54, -54)
    g.fillStyle = ink(c)
    g.fill(new Path2D(mark.match(/ d="([^"]+)"/)![1]))
    g.restore()
  }
  g.fillStyle = '#101010'
  g.fillRect(0, 0, 900, 1900)

  for (let j = 0; j < 460; j++) disk(rand() * 900, rand() * 800, rand() * 1.35, 40 + rand() * 194)
  // 多尺度噪声生成月面的明暗和远近不同的山脊。
  const grid = Float32Array.from({ length: 65536 }, rand)
  function noise(x: number, y: number) {
    const i = Math.floor(x),
      j = Math.floor(y)
    const at = (u: number, v: number) => grid[(u & 255) + ((v & 255) << 8)]
    const f = (n: number) => n * n * (3 - 2 * n),
      a = f(x - i),
      b = f(y - j)
    return (
      ((1 - a) * at(i, j) + a * at(i + 1, j)) * (1 - b) +
      ((1 - a) * at(i, j + 1) + a * at(i + 1, j + 1)) * b
    )
  }
  const image = g.getImageData(0, 0, 900, 1080)
  const put = (x: number, y: number, v: number) => {
    const i = (x + y * 900) * 4
    image.data[i] = image.data[i + 1] = image.data[i + 2] = v
  }
  for (let y = 224; y < 752; y++)
    for (let x = 186; x < 714; x++) {
      const u = (x - 450) / 264,
        v = (y - 488) / 264
      if (u * u + v * v > 1) continue
      const z = Math.sqrt(1 - u * u - v * v)
      let m = 0
      for (let f = 1; f < 128; f *= 2) m += (noise(9 + u * f * 3, 18 + v * f * 3) - 0.5) / Math.sqrt(f)
      put(
        x,
        y,
        Math.max(22, (0.72 * z - 0.52 * u - 0.26 * v + 0.17) * (222 + 86 * m) + (rand() - 0.5) * 22),
      )
    }
  for (let j = 0; j < 8; j++) {
    for (let x = 0; x < 900; x++) {
      let ridge = 548 + 66 * j + sin(x / 146 + j * 1.7) * 87
      for (let f = 1; f < 256; f *= 2) ridge += (120 * (noise((x * f) / 145, 7 * j + 1) - 0.5)) / f ** 0.83
      for (let y = Math.floor(ridge); y < 1080; y++) {
        put(x, y, Math.max(16, 157 - 22 * j + (y - ridge) * 0.25 + (rand() - 0.5) * 13))
      }
    }
  }
  g.putImageData(image, 0, 0)
  function status(c: number) {
    label('9:41', 78, 76, 'bold 35px Arial', c)
    for (let j = 0; j < 4; j++) g.fillRect(682 + 13 * j, 74 - j * 7, 8, -10)
    g.strokeStyle = ink(c)
    g.lineWidth = 3
    g.strokeRect(766, 49, 54, 24)
    g.fillRect(771, 54, 43, 14)
    icon(94, 184, 0.9, c)
    label('Aa', 742, 201, '44px Georgia', c)
    g.fillRect(303, 1865, 294, 9)
  }
  status(250)
  label('C H A P T E R    0 1', 72, 1120, 'bold 24px Arial', 186)
  label('After the Sun', 66, 1240, '104px Georgia')
  label('The last rays of sunlight', 72, 1376, '55px Georgia')
  g.fillStyle = 'white'
  g.beginPath()
  g.roundRect(65, 1409, 156, 74, 10)
  g.fill()
  label('linger', 72, 1462, '55px Georgia', 0)
  label('on the distant', 237, 1462, '55px Georgia')
  label('mountains. Below, the valley', 72, 1548, '55px Georgia')
  label('slowly fades into blue.', 72, 1634, '55px Georgia')
  label('01    /    08', 72, 1796, '28px Arial', 179)
  const cover = texture(g)
  g = context(900, 1900)
  g.fillStyle = '#f5f5f5'
  g.fillRect(0, 0, 900, 1900)
  status(14)
  label('V O C A B U L A R Y', 76, 510, 'bold 26px Arial', 88)
  label('linger', 62, 734, '195px Georgia', 10)
  label('/ˈlɪŋɡər/     verb', 78, 828, 'italic 48px Georgia', 83)
  label('To stay a little longer.', 72, 1006, '53px Georgia', 18)
  label('The last rays of sunlight', 75, 1200, 'italic 54px Georgia', 60)
  label('linger on the distant', 75, 1280, 'italic 54px Georgia', 60)
  label('mountains.', 75, 1360, 'italic 54px Georgia', 60)
  label('01    /    08', 72, 1796, '28px Arial', 90)
  const flash = texture(g)
  const env = context(1024, 512)
  env.fillStyle = '#080808'
  env.fillRect(0, 0, 1024, 512)
  for (const [x, y, w, h, v] of [
    [0, 0, 1024, 80, 245],
    [0, 90, 1024, 48, 115],
    [0, 168, 1024, 16, 255],
    [0, 340, 1024, 74, 188],
    [0, 442, 1024, 70, 250],
    [65, 75, 160, 235, 246],
    [480, 88, 24, 380, 250],
    [660, 118, 240, 185, 210],
    [925, 120, 52, 265, 253],
  ]) {
    env.fillStyle = ink(v)
    env.fillRect(x, y, w, h)
  }
  const e = texture(env)
  e.mapping = T.EquirectangularReflectionMapping
  world.environment = e
  const metal = (v = 165, r = 0.23) =>
    new T.MeshStandardMaterial({ color: new T.Color(ink(v)), roughness: r, metalness: 0.94 })
  const phone = new T.Group()
  world.add(phone)
  function rect(w: number, h: number, r: number) {
    const s = new T.Shape(),
      x = w / 2,
      y = h / 2
    s.moveTo(-x + r, -y)
    s.lineTo(x - r, -y)
    s.absarc(x - r, -y + r, r, -pi / 2, 0)
    s.absarc(x - r, y - r, r, 0, pi / 2)
    s.absarc(-x + r, y - r, r, pi / 2, pi)
    s.absarc(-x + r, -y + r, r, pi, 1.5 * pi)
    s.closePath()
    return s
  }
  function shell(
    w: number,
    h: number,
    r: number,
    z: number,
    d: number,
    b: number,
    m: T.Material,
    x = 0,
    y = 0,
  ) {
    return mesh(
      phone,
      new T.ExtrudeGeometry(rect(w, h, r), {
        depth: d,
        bevelSize: b,
        bevelThickness: b,
        bevelSegments: 6,
        curveSegments: 16,
      }),
      m,
      x,
      y,
      z,
    )
  }

  const satin = metal(113, 0.32),
    rim = metal(236, 0.105),
    seal = basic(0x060606)
  shell(2.096, 4.376, 0.319, -0.078, 0.156, 0.048, satin)
  shell(2.152, 4.432, 0.349, 0.115, 0.005, 0.012, rim)
  shell(2.14, 4.42, 0.343, 0.129, 0.007, 0.012, seal)
  shell(2.122, 4.402, 0.334, 0.138, 0.002, 0.01, metal(50, 0.14))
  const face = new T.ShapeGeometry(rect(2.038, 4.314, 0.301), 32),
    pos = face.attributes.position
  for (let i = 0; i < pos.count; i++)
    face.attributes.uv.setXY(i, pos.getX(i) / 2.038 + 0.5, pos.getY(i) / 4.314 + 0.5)
  const display = mesh(phone, face, new T.MeshBasicMaterial({ map: cover }), 0, 0, 0.157)
  const glass = mesh(
    phone,
    face,
    new T.MeshPhysicalMaterial({
      color: 0x070707,
      metalness: 0.85,
      roughness: 0.075,
      clearcoat: 1,
      transparent: true,
      opacity: 0.085,
      depthWrite: false,
    }),
    0,
    0,
    0.158,
  )
  shell(0.542, 0.141, 0.07, 0.159, 0.001, 0.001, basic(0x000000), 0, 2.016)
  mesh(phone, new T.CircleGeometry(0.042, 40), metal(50, 0.11), 0.19, 2.016, 0.162)
  mesh(phone, new T.CircleGeometry(0.029, 40), seal, 0.19, 2.016, 0.163)
  mesh(phone, new T.CircleGeometry(0.009, 24), basic(0x565656), 0.18, 2.026, 0.164)
  shell(0.43, 0.009, 0.004, 0.156, 0.001, 0.001, seal, 0, 2.175)
  for (const side of [-1, 1]) {
    for (const y of [-1.62, 1.64])
      mesh(phone, new T.BoxGeometry(0.006, 0.033, 0.149), metal(48, 0.5), side * 1.097, y)
    for (const y of side === -1 ? [1.29, 0.78, 0.28] : [0.55]) {
      const length = side === 1 ? 0.59 : y > 1 ? 0.19 : 0.38
      for (const [offset, extra, material] of [
        [1.097, 0.018, seal],
        [1.112, 0, satin],
      ] as const) {
        const key = shell(0.081 + extra, length + extra, 0.04, -0.011, 0.022, 0.009, material)
        key.rotation.y = pi / 2
        key.position.set(side * offset, y, 0)
      }
    }
  }
  for (let i = -7; i <= 7; i++)
    if (Math.abs(i) > 2) {
      const hole = mesh(phone, new T.CircleGeometry(0.025, 16), seal, i * 0.091, -2.238, 0)
      hole.rotation.x = pi / 2
    }
  const port = shell(0.37, 0.089, 0.044, 0, 0.005, 0.002, seal)
  port.position.y = -2.239
  port.rotation.x = pi / 2
  world.add(new T.AmbientLight(0xffffff, 0.45))
  for (const x of [-1, 1]) {
    const l = new T.DirectionalLight(0xffffff, 1.55)
    l.position.set(x, 2, 2)
    world.add(l)
  }
  shell(2.115, 4.395, 0.33, -0.137, 0.01, 0.009, metal(68, 0.52))
  g = context(512, 512)
  icon(256, 256, 9)
  const badge = mesh(
    phone,
    new T.PlaneGeometry(0.45, 0.45),
    new T.MeshBasicMaterial({ map: texture(g), transparent: true, opacity: 0.77 }),
    0,
    0,
    -0.148,
  )
  badge.rotation.y = pi
  shell(1.21, 1.21, 0.257, -0.202, 0.04, 0.026, metal(80, 0.38), 0.325, 1.44)
  for (const [x, y] of [
    [0.62, 1.72],
    [0.62, 1.14],
    [0.055, 1.43],
  ]) {
    for (const [r, d, z, c] of [
      [0.274, 0.075, -0.25, rim],
      [0.261, 0.082, -0.256, satin],
      [0.244, 0.014, -0.302, seal],
      [0.185, 0.006, -0.312, metal(64, 0.16)],
      [0.15, 0.008, -0.317, seal],
      [0.11, 0.004, -0.322, metal(49, 0.06)],
      [0.061, 0.004, -0.325, seal],
    ] as const) {
      const lens = mesh(phone, new T.CylinderGeometry(r, r, d, 80), c, x, y, z)
      lens.rotation.x = pi / 2
    }
    mesh(phone, new T.SphereGeometry(0.024), metal(225), x + 0.05, y + 0.052, -0.318)
  }
  for (const [y, c] of [
    [1.851, 0xdadada],
    [1.01, 0x111111],
  ]) {
    const sensor = mesh(phone, new T.CircleGeometry(0.1, 40), basic(c), 0.058, y, -0.23)
    sensor.rotation.y = pi
  }
  return { phone, display, glass, cover, flash }
}
