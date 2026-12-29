'use strict';

const minZoomPercent = 1, maxZoomPercent = 3200;
const viewportMargin = 25;
const noteSizes = [0, 25, 50, 75, 100];

function validateManifest(data) {
  const object = (value, fields) => value && !Array.isArray(value) && typeof value === 'object'
    && Object.keys(value).length === fields.length && fields.every(key => Object.hasOwn(value, key));
  const fields = (value, names) => { if (!object(value, names.split(' '))) throw new Error('Invalid dynamic SVG schema'); };
  const string = value => typeof value === 'string';
  const isRgbaColor = value => string(value) && /^#[0-9a-f]{8}$/i.test(value);
  const point = value => { fields(value, 'x y'); if (!Number.isFinite(value.x) || !Number.isFinite(value.y)) throw new Error('Invalid point'); };
  fields(data, 'rootId mapBackgroundColor zoomPercent nodes links summaries fontFaces glyphPaths notePanelPosition');
  if (!string(data.rootId) || ![data.nodes, data.links, data.summaries, data.fontFaces, data.glyphPaths].every(Array.isArray)) throw new Error('Invalid manifest');
  if (!isRgbaColor(data.mapBackgroundColor)) throw new Error('Invalid map background color');
  if (!Number.isInteger(data.zoomPercent) || data.zoomPercent < minZoomPercent || data.zoomPercent > maxZoomPercent)
    throw new Error('Invalid zoom percentage');
  if (!['top', 'left', 'right', 'bottom'].includes(data.notePanelPosition)) throw new Error('Invalid note panel position');
  const noteField = value => value === null || (string(value) && value.length > 0);
  const ids = new Map();
  data.nodes.forEach(n => {
    fields(n, 'id parentId label searchText width height artwork edgeColor topOrLeft firstGroup summary summaryHelper alwaysUnfolded collapsed contentVisible linkHref linkIconBounds noteHtml noteImageText');
    if (![n.id, n.label, n.searchText, n.artwork].every(string) || !n.id || ids.has(n.id)
        || !(n.parentId === null || string(n.parentId)) || !(n.linkHref === null || string(n.linkHref))
        || ![n.topOrLeft, n.firstGroup, n.summary, n.summaryHelper, n.alwaysUnfolded, n.collapsed, n.contentVisible].every(v => typeof v === 'boolean')
        || ![n.width, n.height].every(v => Number.isFinite(v) && v >= 0)) throw new Error('Invalid node');
    if (!isRgbaColor(n.edgeColor)) throw new Error('Invalid edge color');
    if (n.linkIconBounds !== null) {
      fields(n.linkIconBounds, 'x y width height');
      const {x, y, width, height} = n.linkIconBounds;
      if (!n.contentVisible || !n.linkHref || ![x, y, width, height].every(Number.isFinite)
          || x < 0 || y < 0 || width <= 0 || height <= 0 || width > n.width - x || height > n.height - y)
        throw new Error('Invalid link icon bounds');
    }
    if (n.summaryHelper && (n.contentVisible || !n.alwaysUnfolded || n.collapsed || !(n.firstGroup || n.summary))) throw new Error('Invalid summary helper');
    if (!noteField(n.noteHtml) || !noteField(n.noteImageText) || (n.noteHtml === null && n.noteImageText !== null)) throw new Error('Invalid note fields');
    if (!n.contentVisible && (n.label || n.searchText || n.artwork || n.linkHref !== null || n.noteHtml !== null || n.width || n.height)) throw new Error('Hidden node contains content');
    ids.set(n.id, n);
  });
  if (!ids.has(data.rootId)) throw new Error('Missing root');
  data.nodes.forEach(n => { if ((n.parentId === null) !== (n.id === data.rootId) || (n.parentId !== null && !ids.has(n.parentId))) throw new Error('Invalid node parent'); });
  const connectorPoints = new Map([
    ['CUBIC_CURVE', ['sourceControl', 'targetControl']],
    ['LINE', []],
    ['LINEAR_PATH', ['sourceBend', 'targetBend']]
  ]);
  data.links.forEach(link => {
    fields(link, 'sourceId targetId resolved geometry');
    if (!ids.get(link.sourceId)?.contentVisible || !ids.get(link.targetId)?.contentVisible) throw new Error('Invalid connector endpoint');
    const style = link.resolved, g = link.geometry;
    fields(style, 'color alpha shape');
    if (!string(style.color) || !/^#[0-9a-f]{6}$/i.test(style.color)
        || !Number.isInteger(style.alpha) || style.alpha < 0 || style.alpha > 255) throw new Error('Invalid connector color');
    if (style.shape === 'EDGE_LIKE') {
      if (g !== null || link.sourceId === link.targetId) throw new Error('Invalid Simulate edge connector');
      return;
    }
    const extraPoints = connectorPoints.get(style.shape);
    if (!extraPoints) throw new Error('Invalid connector shape');
    const points = ['sourceAnchor', 'targetAnchor', ...extraPoints];
    fields(g, 'zoom arrowPolygons strokeWidth strokeDash strokeCap strokeJoin ' + points.join(' '));
    if (g.zoom !== 1 || !Number.isFinite(g.strokeWidth) || g.strokeWidth <= 0
        || ![0,1,2].includes(g.strokeCap) || ![0,1,2].includes(g.strokeJoin)
        || !Array.isArray(g.strokeDash) || !g.strokeDash.every(v => Number.isFinite(v) && v >= 0) || !Array.isArray(g.arrowPolygons)) throw new Error('Invalid connector');
    points.forEach(name => point(g[name]));
    const ends = new Set();
    g.arrowPolygons.forEach(a => {
      fields(a, 'end points');
      if (!['source','target'].includes(a.end) || ends.has(a.end) || !Array.isArray(a.points) || a.points.length < 3) throw new Error('Invalid arrow');
      ends.add(a.end);
      a.points.forEach(point);
    });
  });
  data.summaries.forEach(s => {
    fields(s, 'markerId startMarkerId parentId memberIds summaryChildIds');
    if (![s.markerId, s.startMarkerId, s.parentId].every(id => ids.has(id)) || !ids.get(s.markerId).summary
        || !ids.get(s.startMarkerId).firstGroup || ![s.memberIds, s.summaryChildIds].every(Array.isArray)
        || !s.memberIds.length || !s.summaryChildIds.length || ![...s.memberIds,...s.summaryChildIds].every(id => ids.has(id))) throw new Error('Invalid summary');
  });
  data.fontFaces.forEach((f, index) => {
    fields(f, 'family style weight format data');
    if (f.family !== `export-font-${index}` || !['normal','italic'].includes(f.style) || !Number.isInteger(f.weight) || f.weight < 1 || f.weight > 1000
        || !['truetype','opentype'].includes(f.format) || !string(f.data) || f.data.length % 4 !== 0 || !/^[A-Za-z0-9+/]+={0,2}$/.test(f.data)) throw new Error('Invalid font face');
  });
  data.glyphPaths.forEach(path => {
    fields(path, 'd fillRule');
    if (!['nonzero', 'evenodd'].includes(path.fillRule) || !string(path.d) || !validPathData(path.d)) throw new Error('Invalid glyph path');
  });
}
function validPathData(data) {
  if (data[0] !== 'M') return false;
  const coordinate = /-?(?:\d+(?:\.\d+)?|\.\d+)/y;
  const counts = { M: 2, L: 2, Q: 4, C: 6, Z: 0 };
  let index = 0;
  while (index < data.length) {
    const count = counts[data[index++]];
    if (count === undefined) return false;
    for (let i = 0; i < count; i++) {
      const start = index;
      while (data[index] === ' ') index++;
      if (i > 0 && start === index) return false;
      coordinate.lastIndex = index;
      const match = coordinate.exec(data);
      if (!match || !Number.isFinite(Number(match[0]))) return false;
      index = coordinate.lastIndex;
    }
    while (data[index] === ' ') index++;
  }
  return true;
}

function startViewer(data, render) {
  validateManifest(data);
  const nodes = data.nodes.map(n => ({ ...n, children: [], collapsed: n.collapsed && !n.alwaysUnfolded, visible: false, x: 0, y: 0 }));
  const byId = new Map(nodes.map(n => [n.id, n]));
  nodes.forEach(n => { if (n.parentId != null) byId.get(n.parentId).children.push(n); });
  const root = byId.get(data.rootId);
  if (!root) throw new Error('No root node');
  const visited = new Set();
  function validate(n, ancestors = new Set()) {
    if (ancestors.has(n.id)) throw new Error('Cycle in manifest');
    visited.add(n.id); const next = new Set(ancestors).add(n.id); n.children.forEach(c => validate(c, next));
  }
  validate(root);
  if (visited.size !== nodes.length) throw new Error('Manifest must be a single rooted tree');
  function assignSide(n, left = false) { n.left = left; n.children.forEach(c => assignSide(c, n === root ? c.topOrLeft === true : left)); }
  assignSide(root);
  const contentNodes = nodes.filter(n => n.contentVisible);
  const noteNodes = contentNodes.filter(n => n.noteHtml !== null);
  const notes = new Map();
  const summaries = data.summaries.map(s => ({ ...s, members: s.memberIds.map(id => byId.get(id)), labels: [byId.get(s.markerId)] }));
  const groupedMarkers = new Set(summaries.map(s => s.markerId));
  nodes.forEach(n => {
    const groups = summaries.filter(s => s.parentId === n.id);
    const groupedIds = new Set(groups.flatMap(s => [...s.memberIds, s.markerId, s.startMarkerId]));
    n.items = [];
    n.children.forEach(c => {
      const group = groups.find(s => s.memberIds[0] === c.id);
      if (group) n.items.push(group);
      else if (!groupedIds.has(c.id) && (c.contentVisible || c.children.length)) n.items.push(c);
    });
  });
  const collapsibleNodes = nodes.filter(canFold);

  function canFold(n) {
    return n.items.length > 0 && !n.alwaysUnfolded;
  }

  function setAllCollapsed(collapsed) {
    collapsibleNodes.forEach(n => { n.collapsed = collapsed && n !== root; });
  }

  function expandAncestors(node) {
    for (let parent = byId.get(node.parentId); parent; parent = byId.get(parent.parentId))
      parent.collapsed = false;
  }

  function nodeAtFragment(fragment) {
    if (!fragment || fragment === '#') return null;
    let id = fragment.slice(1);
    try { id = decodeURIComponent(id); } catch {}
    const node = byId.get(id);
    return node?.contentVisible ? node : null;
  }

  function edgeOrigin(node, drawnBrackets) {
    if (!node.contentVisible || groupedMarkers.has(node.id)) return null;
    let parent = byId.get(node.parentId);
    if (!parent?.visible) return null;
    if (parent.summaryHelper) {
      while (parent?.visible && parent.summaryHelper) {
        const bracket = drawnBrackets.get(parent.id);
        if (bracket) return bracket;
        parent = byId.get(parent.parentId);
      }
      return parent?.visible && parent.contentVisible ? parent : null;
    }
    return parent.contentVisible || parent.summary ? parent : null;
  }

  function layout() {
    nodes.forEach(n => { n.visible = false; });
    const span = items => items.reduce((sum,c) => sum + c.span, 0) + 24 * Math.max(0, items.length - 1);
    const leftOf = item => item.members ? item.members[0].left : item.left;
    function measure(n) {
      n.visible = true;
      if (n.collapsed || !n.items.length) n.span = n.height;
      else {
        n.items.forEach(item => {
          if (item.members) {
            [...item.members, ...item.labels].forEach(measure);
            item.span = Math.max(span(item.members), span(item.labels));
          } else measure(item);
        });
        n.span = n === root ? Math.max(n.height, span(n.items.filter(leftOf)), span(n.items.filter(c => !leftOf(c)))) : Math.max(n.height, span(n.items));
      }
      return n.span;
    }
    function subtree(n) { return n.visible ? [n, ...n.children.flatMap(subtree)] : n.children.flatMap(subtree); }
    function positionStack(children, xFor, centerY) {
      let top = centerY - span(children) / 2;
      children.forEach(c => { position(c, xFor(c), top + c.span / 2); top += c.span + 24; });
    }
    function position(n, x, centerY) {
      n.x = x; n.y = centerY - n.height / 2;
      if (n.collapsed) return;
      const sides = n === root ? [n.items.filter(leftOf), n.items.filter(c => !leftOf(c))] : [n.items];
      sides.forEach(items => {
        let top = centerY - span(items) / 2;
        items.forEach(item => {
          const center = top + item.span / 2;
          const childX = c => c.left ? x - 85 - c.width : x + n.width + 85;
          if (item.members) {
            positionStack(item.members, childX, center);
            const members = item.members.flatMap(subtree), left = item.members[0].left;
            const outer = left ? Math.min(...members.map(c => c.x)) : Math.max(...members.map(c => c.x + c.width));
            item.bracketX = outer + (left ? -30 : 30);
            item.minY = Math.min(...members.map(c => c.y));
            item.maxY = Math.max(...members.map(c => c.y + c.height));
            item.centerY = center;
            positionStack(item.labels, c => left ? outer - 85 - c.width : outer + 85, center);
          } else position(item, childX(item), center);
          top += item.span + 24;
        });
      });
    }
    measure(root); position(root, 0, 0);
    const drawnBrackets = new Map();
    summaries.forEach(summary => {
      if (summary.members.some(n => n.visible)) drawnBrackets.set(summary.markerId, summary);
    });
    return drawnBrackets;
  }

  const state = {
    nodes, byId, root, contentNodes, noteNodes, notes, canFold, setAllCollapsed, expandAncestors,
    nodeAtFragment, layout, edgeOrigin,
    query: '', matches: [], matchIndex: -1, activeId: null,
    select(node) {
      state.activeId = node?.id ?? null;
      return notes.get(state.activeId);
    },
    search(value) {
      const query = String(value).trim().toLocaleLowerCase();
      state.query = query;
      state.matches = query ? contentNodes.filter(n => n.searchText.toLocaleLowerCase().includes(query)
        || notes.get(n.id)?.searchText.includes(query)) : [];
      state.matchIndex = state.matches.length ? 0 : -1;
      return state.matches[0];
    },
    moveMatch(direction) {
      const count = state.matches.length;
      if (!count) return;
      state.matchIndex = (state.matchIndex + direction + count) % count;
      return state.matches[state.matchIndex];
    }
  };
  return render(state);
}

function notePanelSize(show, percent) {
  return {
    contentHidden: percent === 0,
    flexBasis: percent ? percent + '%' : '',
    noteSize: show ? percent : ''
  };
}

function linkBounds(n, artworkWidth) {
  if (n.linkIconBounds) return n.linkIconBounds;
  const side = Math.min(20, n.height);
  return { x: artworkWidth + (n.width - artworkWidth - side) / 2, y: (n.height - side) / 2, width: side, height: side };
}

function edgePath(x1, y1, x2, y2) {
  const mid = (x1 + x2) / 2;
  return `M${x1},${y1} C${mid},${y1} ${mid},${y2} ${x2},${y2}`;
}
function nodeEdgePath(from, to, left) {
  const x1 = left ? from.x - (from.left ? 26 : 0) : from.x + from.width + 26;
  const x2 = left ? to.x + to.width : to.x;
  return edgePath(x1, from.y + from.height / 2, x2, to.y + to.height / 2);
}

function simulateEdgePath(from, to) {
  if (to.x + to.width < from.x) return nodeEdgePath(from, to, true);
  if (from.x + from.width < to.x) return nodeEdgePath(from, to, false);
  return edgePath(from.x + from.width, from.y + from.height / 2, to.x + to.width, to.y + to.height / 2);
}

function connectorGeometry(link, from, to) {
  const style = link.resolved, geometry = link.geometry;
  if (style.shape === 'EDGE_LIKE') return { d: simulateEdgePath(from, to), arrows: [] };
  const x1 = from.x + geometry.sourceAnchor.x, y1 = from.y + geometry.sourceAnchor.y;
  const x2 = to.x + geometry.targetAnchor.x, y2 = to.y + geometry.targetAnchor.y;
  const start = `M${x1},${y1}`, end = `${x2},${y2}`;
  let d;
  switch (style.shape) {
    case 'CUBIC_CURVE':
      d = `${start} C${x1 + geometry.sourceControl.x},${y1 + geometry.sourceControl.y} ${x2 + geometry.targetControl.x},${y2 + geometry.targetControl.y} ${end}`;
      break;
    case 'LINEAR_PATH':
      d = `${start} L${x1 + geometry.sourceBend.x},${y1 + geometry.sourceBend.y} L${x2 + geometry.targetBend.x},${y2 + geometry.targetBend.y} L${end}`;
      break;
    case 'LINE': d = `${start} L${end}`; break;
    default: throw new Error('Unsupported native connector capture');
  }
  const isLine = style.shape === 'LINE';
  const length = isLine ? Math.hypot(x2 - x1, y2 - y1) : 1;
  if (length === 0) return { d, arrows: [] };
  const alongX = isLine ? (x2 - x1) / length : 1, alongY = isLine ? (y2 - y1) / length : 0;
  const arrows = geometry.arrowPolygons.map(arrow => {
    const x = arrow.end === 'source' ? x1 : x2, y = arrow.end === 'source' ? y1 : y2;
    return { end: arrow.end,
      points: arrow.points.map(p => `${x + p.x * alongX - p.y * alongY},${y + p.x * alongY + p.y * alongX}`).join(' ') };
  });
  return { d, arrows };
}

function initialPan(viewportSize, rootStart, rootSize, before, after, scale) {
  const space = viewportSize - rootSize * scale;
  const available = space - 2 * viewportMargin;
  const start = available > 0 && before + after > 0
    ? viewportMargin + available * before / (before + after)
    : space / 2;
  return start - rootStart * scale;
}
function rootPan(box, root, contentNodes, scale) {
  let left = 0, right = 0, above = 0, below = 0;
  for (const n of contentNodes) {
    if (!n.visible) continue;
    left = Math.max(left, root.x - n.x);
    right = Math.max(right, n.x + n.width - (root.x + root.width));
    above = Math.max(above, root.y - n.y);
    below = Math.max(below, n.y + n.height - (root.y + root.height));
  }
  const panX = initialPan(box.width, root.x, root.width, left, right, scale);
  const panY = initialPan(box.height, root.y, root.height, above, below, scale);
  return { panX, panY };
}

function zoomLevels(percent) {
  return [...new Set([100, percent])].sort((a, b) => a - b);
}

function zoomAt({ scale, panX, panY }, target, x, y) {
  const next = Math.max(minZoomPercent / 100, Math.min(maxZoomPercent / 100, target));
  return {
    scale: next,
    panX: x - (x - panX) * next / scale,
    panY: y - (y - panY) * next / scale
  };
}

if (typeof module !== 'undefined') {
  module.exports = { startViewer, noteSizes, notePanelSize, linkBounds, connectorGeometry, rootPan, zoomLevels, zoomAt };
}
