# Evan Wallace WebGL Water reference

`water.js` is retained unmodified from commit
`73eda8be832b649367b25ea5690c1f0181bb56ad`:
https://github.com/evanw/webgl-water/blob/73eda8be832b649367b25ea5690c1f0181bb56ad/water.js

Its header declares copyright 2011 Evan Wallace and MIT. Upstream has no
separate LICENSE file; the standard MIT permission/warranty text accompanies
the retained copyright in `../../third-party-licenses/webgl-water-MIT.txt`.

`HullRipples` translates the local height/vertical-velocity update into pure
Java, adding fixed SI-unit steps, no-flow hull edges, wet/dry masking and
zero-mean displacement. The original WebGL wrapper and pool renderer are not
runtime dependencies. Retrieved 2026-11-02.
