import * as T from 'three'
import { TextGeometry } from 'three/addons/geometries/TextGeometry.js'
import { FontLoader } from 'three/addons/loaders/FontLoader.js'
import data from 'three/examples/fonts/helvetiker_regular.typeface.json'
import { buildPhone, context, texture } from './phone'

const { sin, cos } = Math
const clamp = (x: number) => Math.max(0, Math.min(1, x))
const smooth = (x: number) => clamp(x) ** 2 * (3 - 2 * clamp(x))
const fade = (v: number, a: number, b: number) => smooth((v - a) / (b - a))
const ranges = [
  [-2, 0, 0.42, 1.35],
  [1.64, 2.36, 3.12, 3.95],
  [5.7, 6.35, 7.1, 7.85],
  [8.68, 9.25, 9.86, 10.45],
  [10.94, 11.55, 12.1, 12.8],
  [13.7, 14.66, 15, 16],
]
export function mount(root: HTMLElement) {
  const canvas = root.querySelector('canvas')!
  const sections = root.querySelectorAll('section')
  const renderer = new T.WebGLRenderer({ canvas, antialias: true, alpha: true })
  const cam = new T.PerspectiveCamera(34, 1, 0.03, 100),
    world = new T.Scene()
  cam.position.z = 10
  const { phone, display, glass, cover, flash } = buildPhone(world)
  const word = new T.Group(),
    cloud = new T.Group()
  world.add(word, cloud)
  const font = new FontLoader().parse(data)
  let cursor = 0
  const letters = Array.from('linger', (char) => {
    const geo = new TextGeometry(char, {
      font,
      size: 1,
      depth: 0.15,
      bevelThickness: 0.009,
      bevelSize: 0.008,
      bevelSegments: 3,
    })
    geo.translate(0, -0.36, 0)
    const m = new T.Mesh(geo, [
      new T.MeshBasicMaterial({ transparent: true }),
      new T.MeshPhongMaterial({ color: 0x666666, transparent: true }),
    ])
    m.position.x = cursor
    cursor += data.glyphs[char as keyof typeof data.glyphs].ha / data.resolution
    word.add(m)
    return m
  })
  letters.forEach((m) => (m.position.x -= cursor / 2))
  const terms = Array.from({ length: 36 }, (_, j) => {
    const c = context(768, 180)
    c.textAlign = 'center'
    c.fillStyle = 'white'
    c.font = 'italic 102px Georgia'
    c.fillText(
      [
        'light',
        'linger',
        'twilight',
        'above',
        'last',
        'mountains',
        'daylight',
        'evening',
        'still',
        'rays',
        'sunlight',
        'afterglow',
      ][j % 12],
      384,
      128,
      730,
    )
    const o = new T.Mesh(
      new T.PlaneGeometry(4.2, 0.99),
      new T.MeshBasicMaterial({ map: texture(c), transparent: true, depthWrite: false }),
    )
    o.rotation.z = 0.16 * sin(j)
    cloud.add(o)
    return o
  })
  let mx = 0,
    my = 0,
    dx = 0,
    dy = 0,
    p = 0,
    drag: number | null = null,
    yaw = 0,
    w = 0,
    mobile = false,
    last = 0,
    frame = 0
  const motion = matchMedia('(prefers-reduced-motion:reduce)')
  const events = new AbortController(),
    opts = { signal: events.signal }
  function resize() {
    cam.aspect = innerWidth / innerHeight
    cam.updateProjectionMatrix()
    renderer.setPixelRatio(Math.min(devicePixelRatio, 1.8))
    renderer.setSize(innerWidth, innerHeight)
    mobile = cam.aspect < 0.9
    w = 6.115 * cam.aspect
    request()
  }
  motion.addEventListener('change', request, opts)
  window.addEventListener('resize', resize, opts)
  window.addEventListener('scroll', request, opts)
  canvas.addEventListener(
    'pointerdown',
    (e) => {
      drag = e.clientX
      canvas.setPointerCapture(e.pointerId)
    },
    opts,
  )
  canvas.addEventListener(
    'pointermove',
    (e) => {
      mx = e.clientX / innerWidth - 0.5
      my = e.clientY / innerHeight - 0.5
      if (drag !== null) yaw = (e.clientX - drag) * 0.009
    },
    opts,
  )
  canvas.addEventListener(
    'lostpointercapture',
    () => {
      drag = null
    },
    opts,
  )
  function track(keys: number[][]) {
    let i = 1
    while (i < keys.length - 1 && p > keys[i][0]) i++
    const a = keys[i - 1],
      b = keys[i],
      f = fade(p, a[0], b[0])
    return a.slice(1).map((x, j) => x + (b[j + 1] - x) * f)
  }
  function request() {
    if (!frame) frame = requestAnimationFrame(render)
  }
  function render(now: number) {
    frame = 0
    const reduce = motion.matches
    const dt = Math.min(110, now - last)
    last = now
    const t = reduce ? 0 : now * 0.00052,
      k = reduce ? 1 : 1 - Math.exp(-dt / 132)
    const target = 15 * clamp(scrollY / Math.max(1, root.offsetHeight - innerHeight))
    p += (target - p) * k
    if (Math.abs(p - target) < 0.0002) p = target
    dx += ((reduce ? 0 : mx) - dx) * k
    dy += ((reduce ? 0 : my) - dy) * k
    if (drag === null || reduce) yaw *= 1 - k
    const X = mobile ? 0 : Math.min(w * 0.214, 3.4),
      Y = mobile ? -1.15 : 0,
      S = mobile ? Math.min(0.635, w * 0.325) : Math.min(1.03, w * 0.133)
    const [x, y, z, s, rx, ry, rz] = track([
      [0, X, Y, S * 0.08, S, 0.13, 0.43, -0.22],
      [1.48, 0, 0, 1, 1.14, -0.08, 0.08, -0.07],
      [2.66, -X, Y, 0.32, S, 0.09, -0.46, 0.19],
      [3.65, -X * 0.46, 0.5, 1.6, 1.35, 0.1, -0.2, 0.04],
      [4.67, 0.66, 1.08, 6.8, 1, 0, 0, 0],
      [5.44, 0.68, 1.1, 8.15, 1, 0, 0, 0],
      [6.28, 0.7, 1.1, 9.82, 1, 0, 0, 0],
      [8.4, 0, 0, -24, 0.1, 0, -1, 0],
      [9.2, 0, 0, -23, 0.12, 0.3, -1.35, 0],
      [10.47, 0, 0, -2, 0.99, 0.18, -0.93, -0.21],
      [11.75, -X, Y, 0, S, -0.09, -0.31, 0.12],
      [12.99, 0, 0, 1.44, 1.05, 0.18, -3.32, 0.25],
      [14.04, X * 0.64, Y, 0, S, 0.12, -4.87, -0.19],
      [15, X, Y - (mobile ? 0.17 : 0), 0, S * 0.91, 0, -6.15, -0.09],
    ])
    const still = 1 - fade(p, 3.4, 4.6) + fade(p, 9, 10)
    phone.position.set(x, y + sin(t) * 0.046 * still, z)
    phone.scale.setScalar(s)
    phone.rotation.set(rx + dy * 0.18 * still, ry + dx * 0.37 * still + yaw, rz, 'ZXY')
    phone.visible = p < 5.44 || p > 8.6
    display.material.map = p > 8 && p < 13 ? flash : cover
    const dim = Math.pow(1 - fade(p, 4.92, 5.44), 4) + fade(p, 8.8, 10)
    display.material.color.setScalar(dim)
    glass.material.opacity = 0.072 * dim
    word.visible = p > 5 && p < 8.86
    const [ws, wy, wz, wa] = track([
      [5, 0, 0.03, 8.45, 0],
      [5.44, 0.12, 0.03, 8.87, 0.1],
      [6.55, 1.32, 0.33, 1.6, -0.29],
      [7.18, 1.34, 0.38, 1, 0.15],
      [8.85, 1.55, 0.3, 10.4, 0.91],
    ])
    word.position.set(0, wy, wz)
    word.scale.setScalar(ws * Math.min(1, w * 0.159))
    word.rotation.set(0.14 * sin(t), wa + dx * 0.43, 0.06 * sin(t * 0.52))
    letters.forEach((m, i) => {
      m.position.y = 0 + fade(p, 7.1, 8.6) * sin(i * 2) * 1.4
      m.rotation.y = fade(p, 7, 8.6) * i * 0.42
      m.material.forEach((l) => (l.opacity = fade(p, 5.01, 5.36) * (1 - fade(p, 7.95, 8.7))))
    })
    cloud.visible = p > 7.1 && p < 11.1
    if (cloud.visible)
      terms.forEach((o, j) => {
        const a = j * 2.4 + 0.19 * t + p * 0.68,
          r = 2.2 + (j % 6) * 0.4,
          z = (p - 7.9) * 8 - j * 0.67
        o.position.set(cos(a) * r * Math.min(1, cam.aspect), sin(a) * r, z)
        o.rotation.y = cos(a) * 0.46
        o.material.opacity =
          fade(p, 7.1, 8) *
          (1 - fade(p, 9.6, 11.1)) *
          fade(z, -17, 0) *
          (1 - fade(z, 6, 9)) *
          0.86 *
          (1 -
            fade(p, 8.6, 9.2) *
              (1 - fade(p, 9.9, 10.6)) *
              fade(-o.position.y / (10 - z), 0.04, 0.1) *
              (1 - fade(Math.abs(o.position.x) / (10 - z), 0.14, 0.26)))
        o.scale.setScalar(mobile ? 0.46 : 0.78)
      })

    sections.forEach((section, index) => {
      const [a, b, c, d] = ranges[index]
      const opacity = fade(p, a, b) * (1 - fade(p, c, d))
      section.style.visibility = opacity > 0.01 ? 'visible' : 'hidden'
      section.style.opacity = String(opacity)
      section.style.transform = 'translateY(' + (-50 + 22 * (1 - opacity) * (p < b ? 1 : -1)) + '%)'
    })
    root.querySelector('footer')!.style.opacity = String(1 - fade(p, 0.02, 0.52))
    renderer.render(world, cam)
    if (!reduce) request()
  }
  resize()
  return () => {
    events.abort()
    cancelAnimationFrame(frame)
    world.traverse((obj) => {
      if (obj instanceof T.Mesh) {
        obj.geometry.dispose()
        for (const mat of [obj.material].flat()) {
          mat.map?.dispose()
          mat.dispose()
        }
      }
    })
    cover.dispose()
    flash.dispose()
    world.environment?.dispose()
    renderer.dispose()
  }
}
